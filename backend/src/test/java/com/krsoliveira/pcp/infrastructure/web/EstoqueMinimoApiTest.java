package com.krsoliveira.pcp.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.krsoliveira.pcp.ApiDeTeste;
import com.krsoliveira.pcp.BancoDeTesteIsolado;
import com.krsoliveira.pcp.ComApiDeTeste;
import com.krsoliveira.pcp.ComFornecedoresDeTeste;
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
import org.springframework.jdbc.core.JdbcTemplate;

/** Estoque mínimo do material pela API, com PostgreSQL real: contrato, permissão, trilha e edição simultânea. */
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
@ComFornecedoresDeTeste
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@SuppressWarnings({"unchecked", "rawtypes"})
@ComApiDeTeste
class EstoqueMinimoApiTest {

    private static final int REPETICOES = 5;
    private static final String MATERIAIS = "/api/v1/materiais";
    private static final String ESTOQUE = "/api/v1/estoque";
    private static final String SENHA = "Senha@123";

    @Autowired
    private ApiDeTeste rest;

    @Autowired
    private JdbcTemplate jdbc;

    private String admin;

    @BeforeAll
    void entrarComoAdministrador() {
        admin = entrar("admin@pcp.com", SENHA);
    }

    @Test
    @DisplayName("CA-01, CA-08: define, repete e remove; o material guarda o valor e a trilha, só as mudanças")
    void defineERemove() {
        String material = novoMaterial();
        assertThat(ler(material)).containsEntry("estoqueMinimo", null).containsEntry("versao", 0);

        assertThat(definir(admin, material, 1500.5, 0).getBody())
                .containsEntry("estoqueMinimo", 1500.5)
                .containsEntry("versao", 1);
        assertThat(ler(material))
                .containsEntry("estoqueMinimo", 1500.5)
                .containsEntry("atualizadoPor", "admin@pcp.com");
        assertThat(definir(admin, material, 1500.5, 1).getBody()).containsEntry("versao", 1);
        assertThat(definir(admin, material, null, 1).getBody())
                .containsEntry("estoqueMinimo", null)
                .containsEntry("versao", 2);

        var eventos = (List<Map<String, Object>>) chamar(
                        admin,
                        HttpMethod.GET,
                        "/api/v1/auditoria/eventos?tipoEntidade=MATERIAL&entidadeId=" + material
                                + "&ordem=ANTIGOS_PRIMEIRO",
                        null)
                .getBody()
                .get("itens");
        assertThat(eventos).extracting(e -> e.get("acao")).containsExactly("CRIADO", "ALTERADO", "ALTERADO");
        assertThat(((Map<String, Map<String, Object>>) eventos.get(1).get("detalhes")).get("estoqueMinimo"))
                .containsEntry("de", null)
                .containsEntry("para", "1500.5");
    }

    @Test
    @DisplayName("CA-02, CA-09: valor inválido ou sem versão dá 400 e nada muda; material inexistente, 404")
    void validacao() {
        String material = novoMaterial();

        for (Object invalido : List.of(0, -1, 1.00001, 100_000_000, "muito")) {
            assertThat(definir(admin, material, invalido, 0).getStatusCode().value())
                    .as("%s", invalido)
                    .isEqualTo(400);
        }
        assertThat(definir(admin, material, 10, null).getStatusCode().value()).isEqualTo(400);
        assertThat(definir(admin, "00000000-0000-0000-0000-000000000009", 10, 0)
                        .getStatusCode()
                        .value())
                .isEqualTo(404);

        assertThat(ler(material)).containsEntry("estoqueMinimo", null).containsEntry("versao", 0);
        assertThat(definir(admin, material, 99999999.9999, 0).getStatusCode().value())
                .isEqualTo(200);
    }

    @Test
    @DisplayName("CA-09: sem login 401; só a permissão própria define o mínimo")
    void permissoes() {
        String material = novoMaterial();

        assertThat(rest.exchange(
                                MATERIAIS + "/" + material + "/estoque-minimo",
                                HttpMethod.PUT,
                                new HttpEntity<>(Map.of("quantidade", 1, "versao", 0), json()),
                                Map.class)
                        .getStatusCode()
                        .value())
                .isEqualTo(401);
        for (String outra : List.of("MATERIAL_CADASTRAR", "MATERIAL_VISUALIZAR", "ESTOQUE_VISUALIZAR")) {
            assertThat(definir(usuarioCom(outra), material, 10, 0)
                            .getStatusCode()
                            .value())
                    .as(outra)
                    .isEqualTo(403);
        }
        assertThat(definir(usuarioCom("MATERIAL_DEFINIR_ESTOQUE_MINIMO"), material, 10, 0)
                        .getStatusCode()
                        .value())
                .isEqualTo(200);
    }

    @Test
    @DisplayName(
            "CA-03 a CA-06: a consulta mostra o mínimo; bloqueado e vencido não contam; filtro e resumo têm o mesmo total")
    void consultaDoEstoque() {
        String justo = materialComLotes("Consulta justo", Map.of("J1", 100));
        String falta = materialComLotes("Consulta falta", Map.of("F1", 99.9999));
        String bloqueado = materialComLotes("Consulta bloqueado", Map.of("B1", 80, "B2", 50));
        String vencido = materialComLotes("Consulta vencido", Map.of("V1", 80, "V2", 50));
        jdbc.update("UPDATE lote SET status = 'BLOQUEADO' WHERE numero_lote = 'B2'");
        jdbc.update("UPDATE lote SET data_validade = DATE '2026-08-10' WHERE numero_lote = 'V2'");
        String semLote = material("Consulta sem lote");
        for (String comMinimo : List.of(justo, falta, bloqueado, vencido, semLote)) {
            definir(admin, comMinimo, 100, 0);
        }
        String semMinimo = material("Consulta sem mínimo");

        assertThat(abaixo("&busca=consulta"))
                .extracting(i -> i.get("materialId"))
                .containsExactlyInAnyOrder(falta, bloqueado, vencido, semLote);
        assertThat(abaixo("&busca=consulta&somenteComSaldo=true")).hasSize(3);
        assertThat(abaixo("&busca=consulta&tipo=PRODUTO_ACABADO")).isEmpty();

        Map<String, Object> noEstoque = estoque("?busca=consulta bloqueado").getFirst();
        assertThat(noEstoque)
                .containsEntry("estoqueMinimo", 100.0)
                .containsEntry("abaixoDoMinimo", true)
                .containsEntry("versaoDoMaterial", 1)
                .containsEntry("saldoDisponivel", 80.0)
                .containsEntry("saldoIndisponivel", 50.0);
        assertThat(estoque("?busca=consulta sem mínimo").getFirst())
                .containsEntry("materialId", semMinimo)
                .containsEntry("estoqueMinimo", null)
                .containsEntry("abaixoDoMinimo", false)
                .containsEntry("versaoDoMaterial", 0);

        assertThat(chamar(admin, HttpMethod.GET, ESTOQUE + "/resumo", null)
                        .getBody()
                        .get("materiaisAbaixoDoMinimo"))
                .isEqualTo(chamar(admin, HttpMethod.GET, ESTOQUE + "/pesquisa?abaixoDoMinimo=true&tamanho=1", null)
                        .getBody()
                        .get("total"));
    }

    @RepeatedTest(REPETICOES)
    @DisplayName("CA-07: duas edições da mesma versão ao mesmo tempo: uma grava, a outra recebe 409 EDICAO_CONCORRENTE")
    void edicaoSimultanea() throws Exception {
        String material = novoMaterial();

        var respostas = emParalelo(() -> definir(admin, material, 10, 0), () -> definir(admin, material, 20, 0));

        assertThat(status(respostas)).containsExactlyInAnyOrder(200, 409);
        assertThat(respostas)
                .filteredOn(r -> r.getStatusCode().value() == 409)
                .singleElement()
                .satisfies(r -> assertThat(r.getBody()).containsEntry("codigo", "EDICAO_CONCORRENTE"));
        assertThat(ler(material)).containsEntry("versao", 1);
    }

    // ------------------------------------------------------------------ apoio

    private String novoMaterial() {
        return material("Aço");
    }

    private String material(String descricao) {
        return id(post(
                admin, MATERIAIS, Map.of("descricao", descricao, "tipo", "MATERIA_PRIMA", "unidadeDeMedida", "kg")));
    }

    private String materialComLotes(String descricao, Map<String, Number> quantidadePorLote) {
        String material = material(descricao);
        id(post(
                admin,
                "/api/v1/notas-fiscais",
                Map.of(
                        "fornecedor",
                        "Fornecedor",
                        "numero",
                        "NF " + descricao,
                        "dataEmissao",
                        "2026-08-01",
                        "dataRecebimento",
                        "2026-08-02",
                        "itens",
                        quantidadePorLote.entrySet().stream()
                                .map(lote -> Map.of(
                                        "materialId",
                                        material,
                                        "numeroLote",
                                        lote.getKey(),
                                        "quantidade",
                                        lote.getValue(),
                                        "dataFabricacao",
                                        "2026-08-01",
                                        "dataValidade",
                                        "2099-08-01"))
                                .toList())));
        return material;
    }

    private List<Map<String, Object>> abaixo(String outrosFiltros) {
        return estoque("?abaixoDoMinimo=true" + outrosFiltros);
    }

    private List<Map<String, Object>> estoque(String consulta) {
        return (List<Map<String, Object>>) chamar(admin, HttpMethod.GET, ESTOQUE + "/pesquisa" + consulta, null)
                .getBody()
                .get("itens");
    }

    private Map<String, Object> ler(String material) {
        return chamar(admin, HttpMethod.GET, MATERIAIS + "/" + material, null).getBody();
    }

    private ResponseEntity<Map> definir(String token, String material, Object quantidade, Integer versao) {
        Map<String, Object> corpo = new HashMap<>();
        corpo.put("quantidade", quantidade);
        corpo.put("versao", versao);
        return chamar(token, HttpMethod.PUT, MATERIAIS + "/" + material + "/estoque-minimo", corpo);
    }

    private static List<Integer> status(List<ResponseEntity<Map>> respostas) {
        return respostas.stream().map(r -> r.getStatusCode().value()).toList();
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
