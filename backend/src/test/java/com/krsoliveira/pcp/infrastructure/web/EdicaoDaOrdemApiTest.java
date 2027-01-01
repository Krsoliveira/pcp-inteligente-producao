package com.krsoliveira.pcp.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.krsoliveira.pcp.ApiDeTeste;
import com.krsoliveira.pcp.BancoDeTesteIsolado;
import com.krsoliveira.pcp.ComApiDeTeste;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

/** Edição da ordem em planejamento pela API, com PostgreSQL real: permissão, contrato, transação e corrida. */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "app.admin.nome=Administrador de Teste",
            "app.admin.email=admin@pcp.com",
            "app.admin.senha=Senha@123",
            "pcp.seguranca.rate-limit.login=1000",
            "pcp.seguranca.rate-limit.registrar=1000"
        })
@BancoDeTesteIsolado
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@SuppressWarnings({"unchecked", "rawtypes"})
@ComApiDeTeste
class EdicaoDaOrdemApiTest {

    private static final int REPETICOES = 5;
    private static final String ORDENS = "/api/v1/ordens-producao";

    @Autowired
    private ApiDeTeste rest;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private TransactionTemplate transacao;

    private String token;
    private String produto;
    private String lista;
    /** Base 1000 e componente mínimo: numa ordem pequena, arredonda para zero e a projeção é recusada. */
    private String listaQueArredondaParaZero;

    @BeforeAll
    void prepararMassa() {
        token = entrar("admin@pcp.com");
        String aco = material("Aço", "MATERIA_PRIMA");
        produto = material("Viga", "PRODUTO_ACABADO");
        lista = listaAtiva(aco, "v1", 1, 2.5);
        listaQueArredondaParaZero = listaAtiva(aco, "v2", 1000, 0.001);
    }

    @Test
    @DisplayName("editar a quantidade refaz o consumo, devolve a versão nova e aparece no histórico da ordem")
    void editaQuantidade() {
        String ordem = novaOrdem();

        ResponseEntity<Map> resposta = editar(ordem, lista, 20, 0);

        assertThat(resposta.getStatusCode().value()).isEqualTo(200);
        assertThat(resposta.getBody()).containsEntry("quantidade", 20).containsEntry("versao", 1);
        assertThat(planejado(ordem)).isEqualTo(50.0);
        Map eventos = rest.exchange(
                        "/api/v1/auditoria/eventos?entidadeId=" + ordem,
                        HttpMethod.GET,
                        comAuth(token, null),
                        Map.class)
                .getBody();
        assertThat((List<Map<String, Object>>) eventos.get("itens")).anySatisfy(e -> {
            assertThat(e).containsEntry("acao", "ALTERADO");
            assertThat(e.get("detalhes")).isEqualTo(Map.of("quantidade", Map.of("de", 10, "para", 20)));
        });
    }

    @Test
    @DisplayName("ordem liberada responde 422")
    void ordemLiberada() {
        String ordem = novaOrdem();
        assertThat(liberar(ordem)).isEqualTo(200);

        assertThat(editar(ordem, lista, 20, 1).getStatusCode().value()).isEqualTo(422);
    }

    @Test
    @DisplayName("sem versão responde 400; ordem inexistente, 404")
    void pedidoInvalido() {
        ResponseEntity<Map> semVersao = editar(novaOrdem(), lista, 20, null);

        assertThat(semVersao.getStatusCode().value()).isEqualTo(400);
        assertThat((Map<String, Object>) semVersao.getBody().get("erros")).containsOnlyKeys("versao");
        assertThat(editar("00000000-0000-0000-0000-000000000000", lista, 20, 0)
                        .getStatusCode()
                        .value())
                .isEqualTo(404);
    }

    @Test
    @DisplayName("quem não tem ORDEM_EDITAR recebe 403")
    void semPermissao() {
        rest.postForEntity(
                "/api/v1/auth/registrar",
                new HttpEntity<>(
                        Map.of("nome", "Visitante", "email", "visitante@pcp.com", "senha", "Senha@123"), json()),
                Map.class);

        assertThat(rest.exchange(
                                ORDENS + "/" + novaOrdem(),
                                HttpMethod.PUT,
                                comAuth(entrar("visitante@pcp.com"), pedido(lista, 20, 0)),
                                Map.class)
                        .getStatusCode()
                        .value())
                .isEqualTo(403);
    }

    @Test
    @DisplayName("se refazer o consumo falha, nem a ordem nem as linhas antigas mudam")
    void falhaNaoGravaNada() {
        String ordem = novaOrdem();

        assertThat(editar(ordem, listaQueArredondaParaZero, 1, 0)
                        .getStatusCode()
                        .value())
                .isEqualTo(422);

        assertThat(buscar(ordem))
                .containsEntry("quantidade", 10)
                .containsEntry("versao", 0)
                .containsEntry("listaTecnicaId", lista);
        assertThat(planejado(ordem)).isEqualTo(25.0);
    }

    @RepeatedTest(REPETICOES)
    @DisplayName("duas edições ao mesmo tempo: uma vale, a outra recebe 409, e o consumo é o da que valeu")
    void edicoesSimultaneas() throws Exception {
        String ordem = novaOrdem();

        List<Integer> respostas = emParalelo(
                () -> editar(ordem, lista, 20, 0).getStatusCode().value(),
                () -> editar(ordem, lista, 40, 0).getStatusCode().value());

        assertThat(respostas).containsExactlyInAnyOrder(200, 409);
        assertThat(planejado(ordem)).isEqualTo(respostas.get(0) == 200 ? 50.0 : 100.0);
    }

    @RepeatedTest(REPETICOES)
    @DisplayName("editar enquanto libera: a liberação vale, e a edição só entra se vier antes")
    void edicaoContraLiberacao() throws Exception {
        String ordem = novaOrdem();

        List<Integer> respostas =
                emParalelo(() -> editar(ordem, lista, 20, 0).getStatusCode().value(), () -> liberar(ordem));

        assertThat(respostas.get(1)).isEqualTo(200);
        assertThat(respostas.get(0)).isIn(200, 422);
        boolean editou = respostas.get(0) == 200;
        assertThat(buscar(ordem)).containsEntry("status", "LIBERADA").containsEntry("quantidade", editou ? 20 : 10);
        assertThat(planejado(ordem)).isEqualTo(editou ? 50.0 : 25.0);
    }

    @Test
    @DisplayName(
            "CA-02, CA-03, CA-04: a API recusa centro desativado ou não cadastrado, e a ordem pode manter o que já tem")
    void centroDaOrdem() {
        String ordem = idDe(criarNoCentro("Estamparia"));
        jdbc.update("UPDATE centro_de_trabalho SET ativo = FALSE WHERE nome = 'Estamparia'");

        assertThat(criarNoCentro("Estamparia").getStatusCode().value()).isEqualTo(422);
        assertThat(criarNoCentro("estamparia").getStatusCode().value()).isEqualTo(422);
        assertThat(editarNoCentro(ordem, "Corte", 0)).isEqualTo(422);
        assertThat(buscar(ordem)).containsEntry("versao", 0).containsEntry("centroDeTrabalho", "Estamparia");
        assertThat(editarNoCentro(ordem, "Estamparia", 0)).isEqualTo(200);
        assertThat(editarNoCentro(ordem, "Montagem", 1)).isEqualTo(200);
        assertThat(editarNoCentro(ordem, "Estamparia", 2)).isEqualTo(422);
    }

    @Test
    @DisplayName("CA-06: a criação espera quem está desativando o centro e é recusada, sem erro 500")
    void criacaoEsperaADesativacao() throws Exception {
        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            Future<Integer> criacao = transacao.execute(status -> {
                jdbc.update("UPDATE centro_de_trabalho SET ativo = FALSE WHERE nome = 'Tratamento Térmico'");
                Future<Integer> pedido = pool.submit(() ->
                        criarNoCentro("Tratamento Térmico").getStatusCode().value());
                assertThatThrownBy(() -> pedido.get(1, TimeUnit.SECONDS)).isInstanceOf(TimeoutException.class);
                return pedido;
            });

            assertThat(criacao.get(10, TimeUnit.SECONDS)).isEqualTo(422);
        } finally {
            pool.shutdown();
        }
    }

    // ------------------------------------------------------------------ apoio

    private ResponseEntity<Map> criarNoCentro(String centro) {
        return rest.postForEntity(
                ORDENS,
                comAuth(
                        token,
                        Map.of(
                                "materialId",
                                produto,
                                "listaTecnicaId",
                                lista,
                                "centroDeTrabalho",
                                centro,
                                "quantidade",
                                10,
                                "inicioPlanejado",
                                "2026-09-01",
                                "fimPlanejado",
                                "2026-09-10")),
                Map.class);
    }

    private int editarNoCentro(String ordem, String centro, int versao) {
        Map<String, Object> corpo = pedido(lista, 10, versao);
        corpo.put("centroDeTrabalho", centro);
        return rest.exchange(ORDENS + "/" + ordem, HttpMethod.PUT, comAuth(token, corpo), Map.class)
                .getStatusCode()
                .value();
    }

    private List<Integer> emParalelo(Callable<Integer> primeira, Callable<Integer> segunda) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            CountDownLatch largada = new CountDownLatch(1);
            List<Future<Integer>> futuros = new ArrayList<>();
            for (Callable<Integer> chamada : List.of(primeira, segunda)) {
                futuros.add(pool.submit(() -> {
                    largada.await();
                    return chamada.call();
                }));
            }
            largada.countDown();
            return List.of(futuros.get(0).get(), futuros.get(1).get());
        } finally {
            pool.shutdown();
        }
    }

    private ResponseEntity<Map> editar(String ordem, String listaTecnica, int quantidade, Integer versao) {
        return rest.exchange(
                ORDENS + "/" + ordem,
                HttpMethod.PUT,
                comAuth(token, pedido(listaTecnica, quantidade, versao)),
                Map.class);
    }

    private static Map<String, Object> pedido(String listaTecnica, int quantidade, Integer versao) {
        Map<String, Object> corpo = new HashMap<>(Map.of(
                "listaTecnicaId",
                listaTecnica,
                "centroDeTrabalho",
                "Usinagem CNC",
                "quantidade",
                quantidade,
                "inicioPlanejado",
                "2026-09-01",
                "fimPlanejado",
                "2026-09-10"));
        corpo.put("versao", versao);
        return corpo;
    }

    private int liberar(String ordem) {
        return rest.exchange(
                        ORDENS + "/" + ordem + "/status",
                        HttpMethod.PATCH,
                        comAuth(token, Map.of("status", "LIBERADA")),
                        Map.class)
                .getStatusCode()
                .value();
    }

    private Map<String, Object> buscar(String ordem) {
        return rest.exchange(ORDENS + "/" + ordem, HttpMethod.GET, comAuth(token, null), Map.class)
                .getBody();
    }

    /** Quantidade planejada da única linha de consumo da ordem. */
    private double planejado(String ordem) {
        List<Map<String, Object>> linhas = rest.exchange(
                        ORDENS + "/" + ordem + "/consumos", HttpMethod.GET, comAuth(token, null), List.class)
                .getBody();
        assertThat(linhas).hasSize(1);
        return ((Number) linhas.get(0).get("quantidadePlanejada")).doubleValue();
    }

    private String novaOrdem() {
        return (String) rest.postForEntity(
                        ORDENS,
                        comAuth(
                                token,
                                Map.of(
                                        "materialId",
                                        produto,
                                        "listaTecnicaId",
                                        lista,
                                        "centroDeTrabalho",
                                        "Usinagem CNC",
                                        "quantidade",
                                        10,
                                        "inicioPlanejado",
                                        "2026-09-01",
                                        "fimPlanejado",
                                        "2026-09-10")),
                        Map.class)
                .getBody()
                .get("id");
    }

    private String listaAtiva(String componente, String versao, int base, double quantidadePlanejada) {
        String id = idDe(rest.postForEntity(
                "/api/v1/listas-tecnicas",
                comAuth(
                        token,
                        Map.of(
                                "materialId",
                                produto,
                                "versao",
                                versao,
                                "quantidadeBase",
                                base,
                                "itens",
                                List.of(Map.of(
                                        "materialComponenteId",
                                        componente,
                                        "quantidadePlanejada",
                                        quantidadePlanejada,
                                        "unidadeDeMedida",
                                        "kg")))),
                Void.class));
        rest.exchange("/api/v1/listas-tecnicas/" + id + "/ativar", HttpMethod.PATCH, comAuth(token, null), Void.class);
        return id;
    }

    private String material(String descricao, String tipo) {
        return idDe(rest.postForEntity(
                "/api/v1/materiais",
                comAuth(token, Map.of("descricao", descricao, "tipo", tipo, "unidadeDeMedida", "kg")),
                Void.class));
    }

    private String entrar(String email) {
        return (String) rest.postForEntity(
                        "/api/v1/auth/login",
                        new HttpEntity<>(Map.of("email", email, "senha", "Senha@123"), json()),
                        Map.class)
                .getBody()
                .get("token");
    }

    private static String idDe(ResponseEntity<?> resposta) {
        String caminho = resposta.getHeaders().getLocation().getPath();
        return caminho.substring(caminho.lastIndexOf('/') + 1);
    }

    private static HttpEntity<Object> comAuth(String token, Object corpo) {
        HttpHeaders cabecalhos = json();
        cabecalhos.setBearerAuth(token);
        return new HttpEntity<>(corpo, cabecalhos);
    }

    private static HttpHeaders json() {
        HttpHeaders cabecalhos = new HttpHeaders();
        cabecalhos.setContentType(MediaType.APPLICATION_JSON);
        return cabecalhos;
    }
}
