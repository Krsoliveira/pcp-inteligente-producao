package com.krsoliveira.pcp.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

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

/** Cadastro de centros de trabalho pela API, com PostgreSQL real: contrato, permissões, efeito nas ordens e corridas. */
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
class CentrosDeTrabalhoApiTest {

    private static final int REPETICOES = 5;
    private static final String CENTROS = "/api/v1/centros-de-trabalho";
    private static final String ORDENS = "/api/v1/ordens-producao";
    private static final String SENHA = "Senha@123";

    @Autowired
    private ApiDeTeste rest;

    private String admin;
    private String produto;
    private String lista;
    private int sequencia;

    @BeforeAll
    void prepararMassa() {
        admin = entrar("admin@pcp.com", SENHA);
        String aco = material("Aço", "MATERIA_PRIMA");
        produto = material("Viga", "PRODUTO_ACABADO");
        lista = id(post(
                admin,
                "/api/v1/listas-tecnicas",
                Map.of(
                        "materialId",
                        produto,
                        "versao",
                        "v1",
                        "quantidadeBase",
                        1,
                        "itens",
                        List.of(Map.of(
                                "materialComponenteId", aco, "quantidadePlanejada", 2.5, "unidadeDeMedida", "kg")))));
        chamar(admin, HttpMethod.PATCH, "/api/v1/listas-tecnicas/" + lista + "/ativar", null);
    }

    @Test
    @DisplayName("CA-01: nome repetido, sem diferenciar maiúsculas, dá 409; vazio, longo ou sem versão na edição, 400")
    void validacao() {
        assertThat(cadastrar("montagem").getStatusCode().value()).isEqualTo(409);
        assertThat(cadastrar("INSPEÇÃO DE QUALIDADE").getStatusCode().value()).isEqualTo(409);
        assertThat(cadastrar(" ").getStatusCode().value()).isEqualTo(400);
        assertThat(cadastrar("x".repeat(61)).getStatusCode().value()).isEqualTo(400);
        assertThat(editar(novoCentro(), "Sem versão", null).getStatusCode().value())
                .isEqualTo(400);
        assertThat(chamar(admin, HttpMethod.GET, CENTROS + "/00000000-0000-0000-0000-000000000009", null)
                        .getStatusCode()
                        .value())
                .isEqualTo(404);
    }

    @Test
    @DisplayName("pesquisa por trecho do nome e situação, em ordem alfabética e paginada; % é texto comum")
    void pesquisa() {
        String b = id(cadastrar("Lixamento B"));
        cadastrar("Lixamento A");
        acao(admin, b, "desativar");

        assertThat(nomes("?busca=LIXAMENTO")).containsExactly("Lixamento A", "Lixamento B");
        assertThat(nomes("?busca=lixamento&ativo=true")).containsExactly("Lixamento A");
        assertThat(nomes("?busca=lixamento&ativo=false")).containsExactly("Lixamento B");
        assertThat(nomes("?busca=lixamento&tamanho=1&pagina=1")).containsExactly("Lixamento B");
        assertThat(nomes("?busca={curinga}", "%")).isEmpty();
    }

    @Test
    @DisplayName(
            "CA-05: a ordem de um centro desativado mantém o centro e é liberada; ordem nova é recusada até reativar")
    void desativar() {
        String centro = novoCentro();
        String nome = nomeDe(centro);
        String ordem = id(criarOrdem(nome));

        assertThat(acao(admin, centro, "desativar").getBody()).containsEntry("ativo", false);

        assertThat(criarOrdem(nome).getStatusCode().value()).isEqualTo(422);
        for (String status : List.of("LIBERADA", "EM_PRODUCAO")) {
            assertThat(chamar(admin, HttpMethod.PATCH, ORDENS + "/" + ordem + "/status", Map.of("status", status))
                            .getStatusCode()
                            .value())
                    .isEqualTo(200);
        }
        assertThat(ordem(ordem)).containsEntry("centroDeTrabalho", nome);
        assertThat(acao(admin, centro, "desativar").getStatusCode().value()).isEqualTo(422);
        assertThat(acao(admin, centro, "reativar").getStatusCode().value()).isEqualTo(200);
        assertThat(criarOrdem(nome).getStatusCode().value()).isEqualTo(201);
    }

    @Test
    @DisplayName("CA-07, CA-12: o nome novo aparece na ordem, no filtro e nos atrasos; a trilha guarda as mudanças")
    void renomear() {
        String centro = novoCentro();
        String antigo = nomeDe(centro);
        String ordem = id(criarOrdem(antigo));

        ResponseEntity<Map> resposta = editar(centro, antigo + " novo", 0);

        assertThat(resposta.getBody()).containsEntry("nome", antigo + " novo").containsEntry("versao", 1);
        assertThat(ordem(ordem)).containsEntry("centroDeTrabalho", antigo + " novo");
        assertThat(totalDeOrdens(antigo + " novo")).isEqualTo(1);
        assertThat(totalDeOrdens(antigo)).isZero();
        List<Map<String, Object>> atrasos = rest.exchange(
                        "/api/v1/dashboard/atrasos-por-centro", HttpMethod.GET, comToken(admin, null), List.class)
                .getBody();
        assertThat(atrasos)
                .extracting(a -> a.get("centroDeTrabalho"))
                .contains(antigo + " novo")
                .doesNotContain(antigo);

        acao(admin, centro, "desativar");
        acao(admin, centro, "reativar");
        List<Map<String, Object>> eventos =
                itens("/api/v1/auditoria/eventos?tipoEntidade=CENTRO_DE_TRABALHO&entidadeId=" + centro
                        + "&ordem=ANTIGOS_PRIMEIRO");
        assertThat(eventos)
                .extracting(e -> e.get("acao"))
                .containsExactly("CRIADO", "ALTERADO", "STATUS_ALTERADO", "STATUS_ALTERADO");
        assertThat(eventos).allSatisfy(e -> assertThat(e).containsEntry("usuario", "admin@pcp.com"));
        assertThat((Map<String, Object>) eventos.get(1).get("detalhes"))
                .containsEntry("nome", Map.of("de", antigo, "para", antigo + " novo"));
    }

    @Test
    @DisplayName("CA-11: sem login 401; cada ação exige a sua permissão; quem só cria ordens consulta, mas não altera")
    void permissoes() {
        String centro = novoCentro();
        assertThat(rest.getForEntity(CENTROS, Map.class).getStatusCode().value())
                .isEqualTo(401);

        assertThat(statusDasAcoes(usuarioCom("ORDEM_CRIAR"), centro)).containsExactly(200, 200, 403, 403, 403, 403);
        assertThat(statusDasAcoes(usuarioCom("ORDEM_VISUALIZAR"), centro))
                .containsExactly(403, 403, 403, 403, 403, 403);
        assertThat(statusDasAcoes(usuarioCom("CENTRO_VISUALIZAR"), centro))
                .containsExactly(200, 200, 403, 403, 403, 403);
        assertThat(statusDasAcoes(usuarioCom("CENTRO_CADASTRAR"), centro))
                .containsExactly(403, 403, 201, 403, 403, 403);
        assertThat(statusDasAcoes(usuarioCom("CENTRO_EDITAR"), centro)).containsExactly(403, 403, 403, 200, 403, 403);
        assertThat(statusDasAcoes(usuarioCom("CENTRO_DESATIVAR"), centro))
                .containsExactly(403, 403, 403, 403, 200, 200);
    }

    @RepeatedTest(REPETICOES)
    @DisplayName("CA-08: duas edições da mesma versão ao mesmo tempo: uma grava, a outra recebe 409 EDICAO_CONCORRENTE")
    void edicaoSimultanea() throws Exception {
        String centro = novoCentro();
        String nome = nomeDe(centro);

        List<ResponseEntity<Map>> respostas =
                emParalelo(() -> editar(centro, nome + " A", 0), () -> editar(centro, nome + " B", 0));

        assertThat(status(respostas)).containsExactlyInAnyOrder(200, 409);
        assertThat(respostas)
                .filteredOn(r -> r.getStatusCode().value() == 409)
                .singleElement()
                .satisfies(r -> assertThat(r.getBody()).containsEntry("codigo", "EDICAO_CONCORRENTE"));
    }

    @RepeatedTest(REPETICOES)
    @DisplayName("RN-02: dois cadastros simultâneos do mesmo nome, em caixas diferentes: só um passa")
    void cadastroSimultaneo() throws Exception {
        String nome = "Dobra " + (++sequencia);

        assertThat(status(emParalelo(() -> cadastrar(nome), () -> cadastrar(nome.toUpperCase()))))
                .containsExactlyInAnyOrder(201, 409);
    }

    @RepeatedTest(REPETICOES)
    @DisplayName(
            "CA-06: criar ordem enquanto o centro é desativado ou renomeado: criada antes ou recusada com 422, nunca 500")
    void ordemDuranteAMudanca() throws Exception {
        String desativado = novoCentro();
        String nomeDesativado = nomeDe(desativado);
        assertThat(status(emParalelo(() -> criarOrdem(nomeDesativado), () -> acao(admin, desativado, "desativar"))))
                .isIn(List.of(201, 200), List.of(422, 200));

        String renomeado = novoCentro();
        String nome = nomeDe(renomeado);
        List<Integer> respostas =
                status(emParalelo(() -> criarOrdem(nome), () -> editar(renomeado, nome + " novo", 0)));
        assertThat(respostas).isIn(List.of(201, 200), List.of(422, 200));
        assertThat(totalDeOrdens(nome + " novo")).isEqualTo(respostas.get(0) == 201 ? 1 : 0);
    }

    // ------------------------------------------------------------------ apoio

    /** Listar, buscar, cadastrar, editar, desativar e reativar, nesta ordem. */
    private List<Integer> statusDasAcoes(String token, String centro) {
        Map<String, Object> atual =
                chamar(admin, HttpMethod.GET, CENTROS + "/" + centro, null).getBody();
        return status(List.of(
                chamar(token, HttpMethod.GET, CENTROS, null),
                chamar(token, HttpMethod.GET, CENTROS + "/" + centro, null),
                post(token, CENTROS, Map.of("nome", "Permissão " + (++sequencia))),
                chamar(
                        token,
                        HttpMethod.PUT,
                        CENTROS + "/" + centro,
                        Map.of("nome", atual.get("nome"), "descricao", "Editado", "versao", atual.get("versao"))),
                acao(token, centro, "desativar"),
                acao(token, centro, "reativar")));
    }

    private static List<Integer> status(List<ResponseEntity<Map>> respostas) {
        return respostas.stream().map(r -> r.getStatusCode().value()).toList();
    }

    private String novoCentro() {
        return id(cadastrar("Centro " + (++sequencia)));
    }

    private ResponseEntity<Map> cadastrar(String nome) {
        return post(admin, CENTROS, Map.of("nome", nome));
    }

    private ResponseEntity<Map> editar(String centro, String nome, Integer versao) {
        Map<String, Object> corpo = new HashMap<>(Map.of("nome", nome));
        corpo.put("versao", versao);
        return chamar(admin, HttpMethod.PUT, CENTROS + "/" + centro, corpo);
    }

    private ResponseEntity<Map> acao(String token, String centro, String acao) {
        return post(token, CENTROS + "/" + centro + "/" + acao, null);
    }

    private String nomeDe(String centro) {
        return (String) chamar(admin, HttpMethod.GET, CENTROS + "/" + centro, null)
                .getBody()
                .get("nome");
    }

    private List<Object> nomes(String consulta, Object... valores) {
        return itens(CENTROS + consulta, valores).stream()
                .map(c -> c.get("nome"))
                .toList();
    }

    private List<Map<String, Object>> itens(String caminho, Object... valores) {
        return (List<Map<String, Object>>)
                rest.exchange(caminho, HttpMethod.GET, comToken(admin, null), Map.class, valores)
                        .getBody()
                        .get("itens");
    }

    private ResponseEntity<Map> criarOrdem(String centro) {
        return post(
                admin,
                ORDENS,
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
                        "2020-09-01",
                        "fimPlanejado",
                        "2020-09-10"));
    }

    private Map<String, Object> ordem(String id) {
        return chamar(admin, HttpMethod.GET, ORDENS + "/" + id, null).getBody();
    }

    private int totalDeOrdens(String centro) {
        return (int) rest.exchange(
                        ORDENS + "/pesquisa?centro={centro}", HttpMethod.GET, comToken(admin, null), Map.class, centro)
                .getBody()
                .get("total");
    }

    private String material(String descricao, String tipo) {
        return id(post(
                admin, "/api/v1/materiais", Map.of("descricao", descricao, "tipo", tipo, "unidadeDeMedida", "kg")));
    }

    /** Token de um usuário novo cujo perfil só tem a permissão informada. */
    private String usuarioCom(String permissao) {
        String perfil = (String) post(
                        admin,
                        "/api/v1/acessos/perfis",
                        Map.of("nome", "Só " + permissao, "descricao", "", "permissoes", List.of(permissao)))
                .getBody()
                .get("id");
        String email = permissao.toLowerCase() + "@pcp.com";
        post(
                admin,
                "/api/v1/acessos/usuarios",
                Map.of("nome", "Operador", "email", email, "senhaProvisoria", SENHA, "perfilId", perfil));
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
