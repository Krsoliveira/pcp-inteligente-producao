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

/** Cadastro de fornecedores pela API, com PostgreSQL real: contrato, permissões, efeito nas notas e nos lotes e corridas. */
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
class FornecedoresApiTest {

    private static final int REPETICOES = 5;
    private static final String FORNECEDORES = "/api/v1/fornecedores";
    private static final String NOTAS = "/api/v1/notas-fiscais";
    private static final String ORDENS = "/api/v1/ordens-producao";
    private static final String SENHA = "Senha@123";
    /** Exemplo do manual da Receita Federal. */
    private static final String CNPJ = "12.ABC.345/01DE-35";

    private static final String CNPJ_GRAVADO = "12ABC34501DE35";

    @Autowired
    private ApiDeTeste rest;

    private String admin;
    private String aco;
    private int sequencia;

    @BeforeAll
    void prepararMassa() {
        admin = entrar("admin@pcp.com", SENHA);
        aco = material("Aço", "MATERIA_PRIMA");
    }

    @Test
    @DisplayName("CA-01: nome repetido, sem diferenciar maiúsculas, dá 409; vazio, longo ou sem versão na edição, 400")
    void nome() {
        assertThat(cadastrar("Aços Brasil Ltda", null).getStatusCode().value()).isEqualTo(201);

        assertThat(cadastrar("aços brasil ltda", null).getStatusCode().value()).isEqualTo(409);
        assertThat(cadastrar(" ", null).getStatusCode().value()).isEqualTo(400);
        assertThat(cadastrar("x".repeat(151), null).getStatusCode().value()).isEqualTo(400);
        assertThat(editar(novoFornecedor(), "Sem versão", null, null)
                        .getStatusCode()
                        .value())
                .isEqualTo(400);
        assertThat(chamar(admin, HttpMethod.GET, FORNECEDORES + "/00000000-0000-0000-0000-000000000009", null)
                        .getStatusCode()
                        .value())
                .isEqualTo(404);
    }

    @Test
    @DisplayName("CA-02: o CNPJ é gravado sem pontuação; errado ou CPF dá 400 no cadastro e na edição; repetido, 409")
    void cnpj() {
        ResponseEntity<Map> cadastrado = cadastrar("Metais Sul", CNPJ);
        assertThat(cadastrado.getStatusCode().value()).isEqualTo(201);
        assertThat(cadastrado.getBody()).containsEntry("cnpj", CNPJ_GRAVADO).containsEntry("ativo", true);

        String outro = novoFornecedor();
        for (String invalido : List.of("12.ABC.345/01DE-36", "123.456.789-09", "12ABC345")) {
            assertThat(cadastrar("Inválido", invalido).getStatusCode().value())
                    .as(invalido)
                    .isEqualTo(400);
            assertThat(editar(outro, "Inválido", invalido, 0).getStatusCode().value())
                    .as(invalido)
                    .isEqualTo(400);
        }
        assertThat(cadastrar("Tintas Norte", CNPJ_GRAVADO).getStatusCode().value())
                .isEqualTo(409);
        assertThat(editar(outro, "Tintas Norte", CNPJ, 0).getStatusCode().value())
                .isEqualTo(409);
        assertThat(nomes("?busca={trecho}", "12.abc.345")).containsExactly("Metais Sul");
        assertThat(editar(id(cadastrado), "Metais Sul", "", 0).getBody()).containsEntry("cnpj", null);
    }

    @Test
    @DisplayName("pesquisa por trecho do nome e situação, em ordem alfabética e paginada; % é texto comum")
    void pesquisa() {
        String b = id(cadastrar("Parafusos B", null));
        cadastrar("Parafusos A", null);
        acao(admin, b, "desativar");

        assertThat(nomes("?busca=PARAFUSOS")).containsExactly("Parafusos A", "Parafusos B");
        assertThat(nomes("?busca=parafusos&ativo=true")).containsExactly("Parafusos A");
        assertThat(nomes("?busca=parafusos&ativo=false")).containsExactly("Parafusos B");
        assertThat(nomes("?busca=parafusos&tamanho=1&pagina=1")).containsExactly("Parafusos B");
        assertThat(nomes("?busca={curinga}", "%")).isEmpty();
    }

    @Test
    @DisplayName(
            "CA-05: o lote de um fornecedor desativado mostra o nome e é consumido; nota nova é recusada até reativar")
    void desativar() {
        String fornecedor = novoFornecedor();
        String nome = nomeDe(fornecedor);
        String lote = loteDaNota(lancar(nome, "NF-1"));

        assertThat(acao(admin, fornecedor, "desativar").getBody()).containsEntry("ativo", false);

        assertThat(lancar(nome, "NF-2").getStatusCode().value()).isEqualTo(422);
        assertThat(consumir(lote).getStatusCode().value()).isEqualTo(200);
        assertThat(fornecedorDoLote(lote)).isEqualTo(nome);
        assertThat(acao(admin, fornecedor, "desativar").getStatusCode().value()).isEqualTo(422);
        assertThat(acao(admin, fornecedor, "reativar").getStatusCode().value()).isEqualTo(200);
        assertThat(lancar(nome, "NF-2").getStatusCode().value()).isEqualTo(201);
    }

    @Test
    @DisplayName(
            "CA-07, CA-11: o nome novo aparece na nota, no lote e nas buscas; a nota repetida segue recusada; a trilha guarda tudo")
    void renomear() {
        String fornecedor = novoFornecedor();
        String antigo = nomeDe(fornecedor);
        String novo = antigo + " Renomeado";
        ResponseEntity<Map> nota = lancar(antigo, "NF-1");
        String lote = loteDaNota(nota);

        assertThat(editar(fornecedor, novo, null, 0).getBody())
                .containsEntry("nome", novo)
                .containsEntry("versao", 1);

        assertThat(chamar(admin, HttpMethod.GET, NOTAS + "/" + id(nota), null).getBody())
                .containsEntry("fornecedor", novo);
        assertThat(fornecedorDoLote(lote)).isEqualTo(novo);
        assertThat(itens(NOTAS + "/pesquisa?busca={nome}", novo)).hasSize(1);
        assertThat(itens("/api/v1/lotes/pesquisa?busca={nome}", novo)).hasSize(1);
        assertThat(lancar(novo, "NF-1").getStatusCode().value()).isEqualTo(409);
        assertThat(lancar(antigo, "NF-3").getStatusCode().value()).isEqualTo(422);

        acao(admin, fornecedor, "desativar");
        acao(admin, fornecedor, "reativar");
        List<Map<String, Object>> eventos = itens("/api/v1/auditoria/eventos?tipoEntidade=FORNECEDOR&entidadeId="
                + fornecedor + "&ordem=ANTIGOS_PRIMEIRO");
        assertThat(eventos)
                .extracting(e -> e.get("acao"))
                .containsExactly("CRIADO", "ALTERADO", "STATUS_ALTERADO", "STATUS_ALTERADO");
        assertThat(eventos).allSatisfy(e -> assertThat(e).containsEntry("usuario", "admin@pcp.com"));
        assertThat((Map<String, Object>) eventos.get(1).get("detalhes"))
                .containsEntry("nome", Map.of("de", antigo, "para", novo));
    }

    @Test
    @DisplayName("CA-10: sem login 401; cada ação exige a sua permissão; quem só lança notas consulta, mas não altera")
    void permissoes() {
        String fornecedor = novoFornecedor();
        assertThat(rest.getForEntity(FORNECEDORES, Map.class).getStatusCode().value())
                .isEqualTo(401);

        assertThat(statusDasAcoes("NOTA_FISCAL_REGISTRAR", fornecedor)).containsExactly(200, 200, 403, 403, 403, 403);
        assertThat(statusDasAcoes("NOTA_FISCAL_VISUALIZAR", fornecedor)).containsExactly(403, 403, 403, 403, 403, 403);
        assertThat(statusDasAcoes("FORNECEDOR_VISUALIZAR", fornecedor)).containsExactly(200, 200, 403, 403, 403, 403);
        assertThat(statusDasAcoes("FORNECEDOR_CADASTRAR", fornecedor)).containsExactly(403, 403, 201, 403, 403, 403);
        assertThat(statusDasAcoes("FORNECEDOR_EDITAR", fornecedor)).containsExactly(403, 403, 403, 200, 403, 403);
        assertThat(statusDasAcoes("FORNECEDOR_DESATIVAR", fornecedor)).containsExactly(403, 403, 403, 403, 200, 200);
    }

    @RepeatedTest(REPETICOES)
    @DisplayName("CA-08: duas edições da mesma versão ao mesmo tempo: uma grava, a outra recebe 409 EDICAO_CONCORRENTE")
    void edicaoSimultanea() throws Exception {
        String fornecedor = novoFornecedor();
        String nome = nomeDe(fornecedor);

        List<ResponseEntity<Map>> respostas = emParalelo(
                () -> editar(fornecedor, nome + " A", null, 0), () -> editar(fornecedor, nome + " B", null, 0));

        assertThat(status(respostas)).containsExactlyInAnyOrder(200, 409);
        assertThat(respostas)
                .filteredOn(r -> r.getStatusCode().value() == 409)
                .singleElement()
                .satisfies(r -> assertThat(r.getBody()).containsEntry("codigo", "EDICAO_CONCORRENTE"));
    }

    @RepeatedTest(REPETICOES)
    @DisplayName(
            "CA-06: lançar nota enquanto o fornecedor é desativado ou renomeado: entra antes ou é recusada com 422, nunca 500")
    void notaDuranteAMudanca() throws Exception {
        String desativado = novoFornecedor();
        String nomeDesativado = nomeDe(desativado);
        assertThat(status(emParalelo(() -> lancar(nomeDesativado, "NF-1"), () -> acao(admin, desativado, "desativar"))))
                .isIn(List.of(201, 200), List.of(422, 200));

        String renomeado = novoFornecedor();
        String nome = nomeDe(renomeado);
        List<Integer> respostas =
                status(emParalelo(() -> lancar(nome, "NF-1"), () -> editar(renomeado, nome + " Novo", null, 0)));
        assertThat(respostas).isIn(List.of(201, 200), List.of(422, 200));
        assertThat(itens(NOTAS + "/pesquisa?busca={nome}", nome + " Novo")).hasSize(respostas.get(0) == 201 ? 1 : 0);
    }

    // ------------------------------------------------------------------ apoio

    /** Listar, buscar, cadastrar, editar, desativar e reativar, nesta ordem, por quem só tem a permissão. */
    private List<Integer> statusDasAcoes(String permissao, String fornecedor) {
        String token = usuarioCom(permissao);
        Map<String, Object> atual = chamar(admin, HttpMethod.GET, FORNECEDORES + "/" + fornecedor, null)
                .getBody();
        return status(List.of(
                chamar(token, HttpMethod.GET, FORNECEDORES, null),
                chamar(token, HttpMethod.GET, FORNECEDORES + "/" + fornecedor, null),
                post(token, FORNECEDORES, Map.of("nome", "Permissão " + (++sequencia))),
                chamar(
                        token,
                        HttpMethod.PUT,
                        FORNECEDORES + "/" + fornecedor,
                        Map.of("nome", atual.get("nome") + " Editado", "versao", atual.get("versao"))),
                acao(token, fornecedor, "desativar"),
                acao(token, fornecedor, "reativar")));
    }

    private static List<Integer> status(List<ResponseEntity<Map>> respostas) {
        return respostas.stream().map(r -> r.getStatusCode().value()).toList();
    }

    /** O número tem largura fixa para o nome de um não ser trecho do nome de outro. */
    private String novoFornecedor() {
        return id(cadastrar("Fornecedor %03d".formatted(++sequencia), null));
    }

    private ResponseEntity<Map> cadastrar(String nome, String cnpj) {
        Map<String, Object> corpo = new HashMap<>(Map.of("nome", nome));
        corpo.put("cnpj", cnpj);
        return post(admin, FORNECEDORES, corpo);
    }

    private ResponseEntity<Map> editar(String fornecedor, String nome, String cnpj, Integer versao) {
        Map<String, Object> corpo = new HashMap<>(Map.of("nome", nome));
        corpo.put("cnpj", cnpj);
        corpo.put("versao", versao);
        return chamar(admin, HttpMethod.PUT, FORNECEDORES + "/" + fornecedor, corpo);
    }

    private ResponseEntity<Map> acao(String token, String fornecedor, String acao) {
        return post(token, FORNECEDORES + "/" + fornecedor + "/" + acao, null);
    }

    private String nomeDe(String fornecedor) {
        return (String) chamar(admin, HttpMethod.GET, FORNECEDORES + "/" + fornecedor, null)
                .getBody()
                .get("nome");
    }

    private List<Object> nomes(String consulta, Object... valores) {
        return itens(FORNECEDORES + consulta, valores).stream()
                .map(f -> f.get("nome"))
                .toList();
    }

    private List<Map<String, Object>> itens(String caminho, Object... valores) {
        return (List<Map<String, Object>>)
                rest.exchange(caminho, HttpMethod.GET, comToken(admin, null), Map.class, valores)
                        .getBody()
                        .get("itens");
    }

    private ResponseEntity<Map> lancar(String fornecedor, String numero) {
        return post(
                admin,
                NOTAS,
                Map.of(
                        "fornecedor",
                        fornecedor,
                        "numero",
                        numero,
                        "dataEmissao",
                        "2026-08-01",
                        "dataRecebimento",
                        "2026-08-02",
                        "itens",
                        List.of(Map.of(
                                "materialId",
                                aco,
                                "quantidade",
                                10,
                                "numeroLote",
                                "L-" + (++sequencia),
                                "dataFabricacao",
                                "2026-07-01",
                                "dataValidade",
                                "2099-07-01"))));
    }

    private String loteDaNota(ResponseEntity<Map> nota) {
        String numero =
                (String) ((List<Map<String, Object>>) chamar(admin, HttpMethod.GET, NOTAS + "/" + id(nota), null)
                                .getBody()
                                .get("itens"))
                        .get(0)
                        .get("numeroLote");
        return (String)
                itens("/api/v1/lotes/pesquisa?busca={numero}", numero).get(0).get("id");
    }

    private Object fornecedorDoLote(String lote) {
        return chamar(admin, HttpMethod.GET, "/api/v1/lotes/" + lote, null)
                .getBody()
                .get("fornecedor");
    }

    /** Uma ordem em produção que consome 5 kg do lote. */
    private ResponseEntity<Map> consumir(String lote) {
        String viga = material("Viga " + (++sequencia), "PRODUTO_ACABADO");
        String lista = id(post(
                admin,
                "/api/v1/listas-tecnicas",
                Map.of(
                        "materialId",
                        viga,
                        "versao",
                        "v1",
                        "quantidadeBase",
                        1,
                        "itens",
                        List.of(Map.of(
                                "materialComponenteId", aco, "quantidadePlanejada", 5, "unidadeDeMedida", "kg")))));
        chamar(admin, HttpMethod.PATCH, "/api/v1/listas-tecnicas/" + lista + "/ativar", null);
        post(admin, "/api/v1/centros-de-trabalho", Map.of("nome", "Corte de vigas"));
        String ordem = id(post(
                admin,
                ORDENS,
                Map.of(
                        "materialId",
                        viga,
                        "listaTecnicaId",
                        lista,
                        "centroDeTrabalho",
                        "Corte de vigas",
                        "quantidade",
                        1,
                        "inicioPlanejado",
                        "2020-09-01",
                        "fimPlanejado",
                        "2020-09-10")));
        for (String status : List.of("LIBERADA", "EM_PRODUCAO")) {
            chamar(admin, HttpMethod.PATCH, ORDENS + "/" + ordem + "/status", Map.of("status", status));
        }
        List<Map<String, Object>> consumos = rest.exchange(
                        ORDENS + "/" + ordem + "/consumos", HttpMethod.GET, comToken(admin, null), List.class)
                .getBody();
        return chamar(
                admin,
                HttpMethod.PATCH,
                ORDENS + "/" + ordem + "/consumos/" + consumos.get(0).get("id"),
                Map.of("quantidadeConsumida", 5, "alocacoes", List.of(Map.of("loteId", lote, "quantidade", 5))));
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
