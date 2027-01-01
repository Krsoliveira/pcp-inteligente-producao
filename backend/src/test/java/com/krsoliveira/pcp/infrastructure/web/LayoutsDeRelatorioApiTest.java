package com.krsoliveira.pcp.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.krsoliveira.pcp.ApiDeTeste;
import com.krsoliveira.pcp.BancoDeTesteIsolado;
import com.krsoliveira.pcp.ComApiDeTeste;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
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

/** Layouts de relatório pela API, com PostgreSQL real: contrato, dono, permissão, limite e gravações simultâneas. */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "app.admin.nome=Administrador de Teste",
            "app.admin.email=admin@pcp.com",
            "app.admin.senha=Senha@123",
            "pcp.seguranca.rate-limit.login=1000",
            "pcp.seguranca.rate-limit.trocar-senha=1000"
        })
@BancoDeTesteIsolado
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@SuppressWarnings({"unchecked", "rawtypes"})
@ComApiDeTeste
class LayoutsDeRelatorioApiTest {

    private static final int REPETICOES = 5;
    private static final String LAYOUTS = "/api/v1/layouts-de-relatorio";
    private static final String SENHA = "Senha@123";
    private static final List<String> COLUNAS = List.of("saldo", "codigo", "descricao");

    @Autowired
    private ApiDeTeste rest;

    @Autowired
    private JdbcTemplate jdbc;

    private String admin;
    private int pessoas;

    @BeforeAll
    void entrarComoAdministrador() {
        admin = entrar("admin@pcp.com", SENHA);
    }

    @Test
    @DisplayName(
            "CA-08, CA-15: guarda na ordem escolhida, lista por nome, altera, recusa nome repetido e libera o nome ao excluir")
    void cicloDeVida() {
        String ana = pessoaCom("ESTOQUE_VISUALIZAR", "RELATORIO_CONSUMO_VISUALIZAR");
        String semanal = id(criar(ana, "ESTOQUE", "Semanal"));
        id(criar(ana, "ESTOQUE", "anual"));

        assertThat(listar(ana, "ESTOQUE")).extracting(l -> l.get("nome")).containsExactly("anual", "Semanal");
        assertThat(listar(ana, "ESTOQUE").get(1))
                .containsExactlyInAnyOrderEntriesOf(Map.of(
                        "id",
                        semanal,
                        "relatorio",
                        "ESTOQUE",
                        "nome",
                        "Semanal",
                        "colunas",
                        COLUNAS,
                        "orientacao",
                        "PAISAGEM",
                        "versao",
                        0));

        assertThat(criar(ana, "ESTOQUE", "semanal").getStatusCode().value()).isEqualTo(409);
        id(criar(ana, "CONSUMO_DE_ORDENS", "semanal"));
        assertThat(alterar(ana, semanal, "ANUAL", 0).getStatusCode().value()).isEqualTo(409);
        assertThat(alterar(ana, semanal, "Mensal", 0).getBody())
                .containsEntry("nome", "Mensal")
                .containsEntry("versao", 1)
                .containsEntry("colunas", List.of("codigo"))
                .containsEntry("orientacao", "RETRATO");
        assertThat(alterar(ana, semanal, "Outro", 0).getBody()).containsEntry("codigo", "EDICAO_CONCORRENTE");

        assertThat(excluir(ana, semanal)).isEqualTo(204);
        assertThat(excluir(ana, semanal)).isEqualTo(404);
        id(criar(ana, "ESTOQUE", "Mensal"));
    }

    @Test
    @DisplayName("CA-08: corpo inválido dá 400 e nada é guardado")
    void validacao() {
        String ana = pessoaCom("ESTOQUE_VISUALIZAR");
        List<Map<String, Object>> invalidos = List.of(
                Map.of("nome", " "),
                Map.of("nome", "n".repeat(61)),
                Map.of("colunas", List.of()),
                Map.of("colunas", IntStream.range(0, 31).mapToObj(i -> "c" + i).toList()),
                Map.of("colunas", List.of("a", "a")),
                Map.of("colunas", List.of("a;b")),
                Map.of("orientacao", "DIAGONAL"),
                Map.of("relatorio", "LOTES"));

        for (Map<String, Object> troca : invalidos) {
            Map<String, Object> corpo = new HashMap<>(corpo("ESTOQUE", "Semanal"));
            corpo.putAll(troca);
            assertThat(post(ana, LAYOUTS, corpo).getStatusCode().value())
                    .as("%s", troca)
                    .isEqualTo(400);
        }
        assertThat(alterar(ana, UUID.randomUUID().toString(), "Sem versão", null)
                        .getStatusCode()
                        .value())
                .isEqualTo(400);
        assertThat(chamar(ana, HttpMethod.GET, LAYOUTS + "?relatorio=LOTES", null)
                        .getStatusCode()
                        .value())
                .isEqualTo(400);
        assertThat(listar(ana, "ESTOQUE")).isEmpty();
    }

    @Test
    @DisplayName(
            "CA-10: nem outra pessoa nem o Administrador veem, alteram ou excluem o layout; mandar outro dono no corpo não vale")
    void soODono() {
        String ana = pessoaCom("ESTOQUE_VISUALIZAR");
        String bia = pessoaCom("ESTOQUE_VISUALIZAR");
        String daAna = id(criar(ana, "ESTOQUE", "Da Ana"));

        for (String outro : List.of(bia, admin)) {
            assertThat(listar(outro, "ESTOQUE")).extracting(l -> l.get("id")).doesNotContain(daAna);
            assertThat(alterar(outro, daAna, "Roubado", 0).getStatusCode().value())
                    .isEqualTo(404);
            assertThat(excluir(outro, daAna)).isEqualTo(404);
        }
        String donaDaAna = jdbc.queryForObject(
                "SELECT usuario_id::text FROM layout_de_relatorio WHERE id = ?::uuid", String.class, daAna);
        Map<String, Object> corpo = new HashMap<>(corpo("ESTOQUE", "Forjado"));
        corpo.put("usuarioId", donaDaAna);
        post(bia, LAYOUTS, corpo);

        assertThat(listar(ana, "ESTOQUE"))
                .singleElement()
                .satisfies(l -> assertThat(l).containsEntry("nome", "Da Ana").containsEntry("versao", 0));
    }

    @Test
    @DisplayName("CA-11: sem login 401; sem a permissão do relatório 403, mesmo tendo a do outro")
    void permissoes() {
        assertThat(rest.exchange(LAYOUTS + "?relatorio=ESTOQUE", HttpMethod.GET, new HttpEntity<>(json()), Map.class)
                        .getStatusCode()
                        .value())
                .isEqualTo(401);
        String soEstoque = pessoaCom("ESTOQUE_VISUALIZAR");
        String nenhum = pessoaCom("MATERIAL_VISUALIZAR");

        assertThat(criar(soEstoque, "CONSUMO_DE_ORDENS", "X").getStatusCode().value())
                .isEqualTo(403);
        assertThat(chamar(soEstoque, HttpMethod.GET, LAYOUTS + "?relatorio=CONSUMO_DE_ORDENS", null)
                        .getStatusCode()
                        .value())
                .isEqualTo(403);
        assertThat(criar(nenhum, "ESTOQUE", "X").getStatusCode().value()).isEqualTo(403);
        id(criar(soEstoque, "ESTOQUE", "X"));
    }

    @RepeatedTest(REPETICOES)
    @DisplayName("CA-09: com 19 layouts, dois envios ao mesmo tempo: um entra, o outro recebe 422")
    void limiteComEnviosSimultaneos() throws Exception {
        String ana = pessoaCom("ESTOQUE_VISUALIZAR");
        for (int i = 0; i < 19; i++) {
            id(criar(ana, "ESTOQUE", "Layout " + i));
        }

        var respostas = emParalelo(() -> criar(ana, "ESTOQUE", "A"), () -> criar(ana, "ESTOQUE", "B"));

        assertThat(status(respostas)).containsExactlyInAnyOrder(201, 422);
        assertThat(listar(ana, "ESTOQUE")).hasSize(20);
    }

    @RepeatedTest(REPETICOES)
    @DisplayName("CA-13: duas edições da mesma versão ao mesmo tempo: uma grava, a outra recebe 409 EDICAO_CONCORRENTE")
    void edicaoSimultanea() throws Exception {
        String ana = pessoaCom("ESTOQUE_VISUALIZAR");
        String layout = id(criar(ana, "ESTOQUE", "Semanal"));

        var respostas = emParalelo(() -> alterar(ana, layout, "A", 0), () -> alterar(ana, layout, "B", 0));

        assertThat(status(respostas)).containsExactlyInAnyOrder(200, 409);
        assertThat(respostas)
                .filteredOn(r -> r.getStatusCode().value() == 409)
                .singleElement()
                .satisfies(r -> assertThat(r.getBody()).containsEntry("codigo", "EDICAO_CONCORRENTE"));
    }

    // ------------------------------------------------------------------ apoio

    private static Map<String, Object> corpo(String relatorio, String nome) {
        return Map.of("relatorio", relatorio, "nome", nome, "colunas", COLUNAS, "orientacao", "PAISAGEM");
    }

    private ResponseEntity<Map> criar(String token, String relatorio, String nome) {
        return post(token, LAYOUTS, corpo(relatorio, nome));
    }

    private ResponseEntity<Map> alterar(String token, String id, String nome, Integer versao) {
        Map<String, Object> corpo =
                new HashMap<>(Map.of("nome", nome, "colunas", List.of("codigo"), "orientacao", "RETRATO"));
        corpo.put("versao", versao);
        return chamar(token, HttpMethod.PUT, LAYOUTS + "/" + id, corpo);
    }

    private int excluir(String token, String id) {
        return chamar(token, HttpMethod.DELETE, LAYOUTS + "/" + id, null)
                .getStatusCode()
                .value();
    }

    private List<Map<String, Object>> listar(String token, String relatorio) {
        return rest.exchange(LAYOUTS + "?relatorio=" + relatorio, HttpMethod.GET, comToken(token, null), List.class)
                .getBody();
    }

    private static List<Integer> status(List<ResponseEntity<Map>> respostas) {
        return respostas.stream().map(r -> r.getStatusCode().value()).toList();
    }

    /** Token de uma pessoa nova cujo perfil só tem as permissões informadas. */
    private String pessoaCom(String... permissoes) {
        int n = ++pessoas;
        String perfil = (String) post(
                        admin,
                        "/api/v1/acessos/perfis",
                        Map.of("nome", "Perfil " + n, "descricao", "", "permissoes", List.of(permissoes)))
                .getBody()
                .get("id");
        String email = "pessoa" + n + "@pcp.com";
        post(
                admin,
                "/api/v1/acessos/usuarios",
                Map.of("nome", "Pessoa", "email", email, "senhaProvisoria", SENHA, "perfilId", perfil));
        chamar(
                entrar(email, SENHA),
                HttpMethod.PUT,
                "/api/v1/acessos/minha-senha",
                Map.of("senhaAtual", SENHA, "novaSenha", SENHA + "!nova"));
        return entrar(email, SENHA + "!nova");
    }

    private String entrar(String email, String senha) {
        return (String) rest.postForEntity(
                        "/api/v1/auth/login",
                        new HttpEntity<>(Map.of("email", email, "senha", senha), json()),
                        Map.class)
                .getBody()
                .get("token");
    }

    private static List<ResponseEntity<Map>> emParalelo(
            Callable<ResponseEntity<Map>> primeira, Callable<ResponseEntity<Map>> segunda) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            CountDownLatch largada = new CountDownLatch(1);
            List<Future<ResponseEntity<Map>>> futuros = new ArrayList<>();
            for (Callable<ResponseEntity<Map>> chamada : List.of(primeira, segunda)) {
                futuros.add(pool.submit(() -> {
                    largada.await();
                    return chamada.call();
                }));
            }
            largada.countDown();
            return List.of(
                    futuros.get(0).get(30, TimeUnit.SECONDS), futuros.get(1).get(30, TimeUnit.SECONDS));
        } finally {
            pool.shutdownNow();
        }
    }

    private ResponseEntity<Map> post(String token, String caminho, Object corpo) {
        return chamar(token, HttpMethod.POST, caminho, corpo);
    }

    private ResponseEntity<Map> chamar(String token, HttpMethod metodo, String caminho, Object corpo) {
        return rest.exchange(caminho, metodo, comToken(token, corpo), Map.class);
    }

    private static String id(ResponseEntity<?> resposta) {
        assertThat(resposta.getStatusCode().value())
                .as(String.valueOf(resposta.getBody()))
                .isEqualTo(201);
        String caminho = resposta.getHeaders().getLocation().getPath();
        return caminho.substring(caminho.lastIndexOf('/') + 1);
    }

    private static HttpEntity<Object> comToken(String token, Object corpo) {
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
