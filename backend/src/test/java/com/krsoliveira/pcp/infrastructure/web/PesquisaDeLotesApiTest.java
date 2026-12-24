package com.krsoliveira.pcp.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.krsoliveira.pcp.ApiDeTeste;
import com.krsoliveira.pcp.BancoDeTesteIsolado;
import com.krsoliveira.pcp.ComApiDeTeste;
import com.krsoliveira.pcp.ComFornecedoresDeTeste;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

/** A pesquisa paginada de lotes com PostgreSQL real: filtros, limite de tamanho e permissão. */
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
@ComApiDeTeste
@SuppressWarnings({"unchecked", "rawtypes"})
class PesquisaDeLotesApiTest {

    private static final String PESQUISA = "/api/v1/lotes/pesquisa";
    private static final String ESTOQUE = "/api/v1/estoque/";
    private static final String SENHA = "Senha@123";
    private static final int TOTAL_DE_LOTES = 14;
    private static final String ORDENS = "/api/v1/ordens-producao";
    private static final String CODIGO_DA_ORDEM = "OP-ETIQUETA-1";
    /** O mesmo fuso do relógio do sistema: "hoje" do teste é o "hoje" do servidor. */
    private static final LocalDate HOJE = LocalDate.now(ZoneId.of("America/Sao_Paulo"));

    @Autowired
    private ApiDeTeste rest;

    @Autowired
    private JdbcTemplate jdbc;

    private String token;
    private String aco;
    private String cola;
    private String tinta;
    private String loteDeProducao;

    @BeforeAll
    void prepararMassa() {
        token = login("admin@pcp.com", SENHA);
        aco = material("Aço");
        cola = material("Cola");
        tinta = material("Tinta");
        rest.postForEntity(
                "/api/v1/notas-fiscais",
                comToken(
                        token,
                        Map.of(
                                "fornecedor",
                                "Fornecedor",
                                "numero",
                                "NF-PL",
                                "dataEmissao",
                                "2026-08-01",
                                "dataRecebimento",
                                "2026-08-02",
                                "itens",
                                List.of(
                                        item(aco, "ACO-1"),
                                        item(aco, "ACO-2"),
                                        item(cola, "COLA-1"),
                                        item(tinta, "TIN-ONTEM", HOJE.minusDays(1)),
                                        item(tinta, "TIN-AMANHA", HOJE.plusDays(1)),
                                        item(tinta, "TIN-BLOQUEADO-ONTEM", HOJE.minusDays(1)),
                                        item(tinta, "TIN-CONSUMIDO-ONTEM", HOJE.minusDays(1)),
                                        item(tinta, "TIN-VENCIDO-GRAVADO", HOJE.minusDays(9)),
                                        item(tinta, "TIN-30", HOJE.plusDays(30)),
                                        item(tinta, "TIN-HOJE", HOJE),
                                        item(tinta, "TIN-31", HOJE.plusDays(31)),
                                        item(tinta, "TIN-SEM-SALDO", HOJE.plusDays(5)),
                                        item(tinta, "TIN-BLOQUEADO", HOJE.plusDays(5))))),
                Void.class);
        jdbc.update("UPDATE lote SET saldo = 0 WHERE numero_lote = 'TIN-SEM-SALDO'");
        jdbc.update("UPDATE lote SET status = 'BLOQUEADO' WHERE numero_lote LIKE 'TIN-BLOQUEADO%'");
        jdbc.update("UPDATE lote SET status = 'CONSUMIDO', saldo = 0 WHERE numero_lote = 'TIN-CONSUMIDO-ONTEM'");
        jdbc.update("UPDATE lote SET status = 'VENCIDO' WHERE numero_lote = 'TIN-VENCIDO-GRAVADO'");
        loteDeProducao = produzirLote();
    }

    @Test
    @DisplayName("sem filtro, devolve a página com o total; os mais recentes vêm primeiro")
    void semFiltro() {
        Map<String, Object> pagina = pesquisar("?tamanho=2");

        assertThat(pagina)
                .containsEntry("total", TOTAL_DE_LOTES)
                .containsEntry("tamanho", 2)
                .containsEntry("totalPaginas", 7);
        assertThat((List<?>) pagina.get("itens")).hasSize(2);
    }

    @Test
    @DisplayName("filtra por material, por status e por trecho do número, sem diferenciar maiúsculas")
    void filtros() {
        assertThat(numeros(pesquisar("?materialId=" + aco))).containsExactlyInAnyOrder("ACO-1", "ACO-2");
        assertThat(numeros(pesquisar("?busca=cola"))).containsExactly("COLA-1");
        assertThat(numeros(pesquisar("?status=DISPONIVEL&materialId=" + cola))).containsExactly("COLA-1");
    }

    @Test
    @DisplayName("a busca também acha pela nota fiscal e pelo fornecedor")
    void buscaPorNotaEFornecedor() {
        rest.postForEntity(
                "/api/v1/notas-fiscais",
                comToken(
                        token,
                        Map.of(
                                "fornecedor",
                                "Metais Sul",
                                "numero",
                                "NF-OUTRA",
                                "dataEmissao",
                                "2026-08-01",
                                "dataRecebimento",
                                "2026-08-02",
                                "itens",
                                List.of(item(material("Zinco"), "ZIN-1")))),
                Void.class);
        try {
            assertThat(numeros(pesquisar("?busca=nf-outra"))).containsExactly("ZIN-1");
            assertThat(numeros(pesquisar("?busca=METAIS"))).containsExactly("ZIN-1");
            assertThat(numeros(pesquisar("?busca=metais&materialId=" + aco))).isEmpty();
        } finally {
            jdbc.update("DELETE FROM lote WHERE numero_lote = 'ZIN-1'");
        }
    }

    @Test
    @DisplayName("indisponiveis=true: bloqueados ou vencidos, só com saldo; a soma é o saldo indisponível do estoque")
    void indisponiveis() {
        Map<String, Object> pagina = pesquisar("?indisponiveis=true&materialId=" + tinta);

        assertThat(numeros(pagina))
                .containsExactlyInAnyOrder("TIN-ONTEM", "TIN-BLOQUEADO-ONTEM", "TIN-VENCIDO-GRAVADO", "TIN-BLOQUEADO");
        double soma = ((List<Map<String, Object>>) pagina.get("itens"))
                .stream()
                        .mapToDouble(l -> ((Number) l.get("saldo")).doubleValue())
                        .sum();
        assertThat(((Number) obter(ESTOQUE + tinta).get("saldoIndisponivel")).doubleValue())
                .isEqualTo(soma);
    }

    @Test
    @DisplayName(
            "estoque de um material: igual ao da pesquisa e conta todos os lotes; a página de lotes não traz todos")
    void estoqueDeUmMaterial() {
        Map<String, Object> posicao = obter(ESTOQUE + tinta);

        assertThat(posicao)
                .containsEntry("lotesDisponiveis", 4)
                .containsEntry("totalDeLotes", 10)
                .containsEntry("proximoVencimento", HOJE.toString());
        assertThat((List<Object>) obter(ESTOQUE + "pesquisa?busca=Tinta").get("itens"))
                .containsExactly(posicao);
        assertThat(numeros(pesquisar("?tamanho=3&materialId=" + tinta))).hasSize(3);
        assertThat(pesquisar("?tamanho=3&materialId=" + tinta)).containsEntry("total", posicao.get("totalDeLotes"));
    }

    @Test
    @DisplayName("estoque de um material: sem lote vem zerado; inexistente é 404; id inválido é 400; sem login, 401")
    void estoqueDeUmMaterialRecusas() {
        assertThat(obter(ESTOQUE + material("Sem lote")))
                .containsEntry("totalDeLotes", 0)
                .containsEntry("saldoDisponivel", 0)
                .containsEntry("ultimaEntrada", null);
        assertThat(statusDaBusca(token, UUID.randomUUID().toString())).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(statusDaBusca(token, "nao-e-id")).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(rest.getForEntity(ESTOQUE + tinta, String.class).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("o status considera a validade: ontem é vencido, hoje e amanhã não; bloqueado e consumido não mudam")
    void statusConsideraAValidade() {
        assertThat(numeros(pesquisar("?status=VENCIDO"))).containsExactlyInAnyOrder("TIN-ONTEM", "TIN-VENCIDO-GRAVADO");
        assertThat(numeros(pesquisar("?status=DISPONIVEL&materialId=" + tinta)))
                .containsExactlyInAnyOrder("TIN-HOJE", "TIN-AMANHA", "TIN-30", "TIN-31", "TIN-SEM-SALDO");
        assertThat(numeros(pesquisar("?status=BLOQUEADO")))
                .containsExactlyInAnyOrder("TIN-BLOQUEADO", "TIN-BLOQUEADO-ONTEM");
        assertThat(numeros(pesquisar("?status=CONSUMIDO"))).containsExactly("TIN-CONSUMIDO-ONTEM");
        assertThat(obter("/api/v1/dashboard/resumo").get("lotesDisponiveis"))
                .isEqualTo(pesquisar("?status=DISPONIVEL").get("total"));
    }

    @Test
    @DisplayName("todas as respostas mostram o status calculado, e o bloqueado avisa que a validade passou")
    void statusNasRespostas() {
        Map<String, Object> vencido = primeiro("TIN-ONTEM");

        assertThat(vencido).containsEntry("status", "VENCIDO").containsEntry("validadeExpirada", true);
        assertThat(obter("/api/v1/lotes/" + vencido.get("id")))
                .containsEntry("status", "VENCIDO")
                .containsEntry("validadeExpirada", true);
        assertThat(statusDe("TIN-ONTEM", lista("/api/v1/lotes?materialId=" + tinta)))
                .isEqualTo("VENCIDO");
        assertThat(statusDe("TIN-ONTEM", (List<Map<String, Object>>)
                        obter("/api/v1/notas-fiscais/" + vencido.get("notaFiscalId"))
                                .get("itens")))
                .isEqualTo("VENCIDO");
        assertThat(primeiro("TIN-BLOQUEADO-ONTEM"))
                .containsEntry("status", "BLOQUEADO")
                .containsEntry("validadeExpirada", true);
        assertThat(primeiro("TIN-HOJE")).containsEntry("status", "DISPONIVEL").containsEntry("validadeExpirada", false);
    }

    @Test
    @DisplayName("vencendo=true: disponíveis, com saldo e vencendo de hoje a 30 dias, do que vence primeiro ao último")
    void vencendo() {
        Map<String, Object> pagina = pesquisar("?vencendo=true");

        assertThat(numeros(pagina)).containsExactly("TIN-HOJE", "TIN-AMANHA", "TIN-30");
        assertThat(pagina).containsEntry("total", 3);
        assertThat(pesquisar("?vencendo=true&tamanho=1")).containsEntry("total", 3);
        assertThat(numeros(pesquisar("?vencendo=true&materialId=" + aco))).isEmpty();
        assertThat(pesquisar("?vencendo=false")).containsEntry("total", TOTAL_DE_LOTES);
    }

    @Test
    @DisplayName("cada lote da pesquisa diz de que material é, sem exigir a permissão de materiais")
    void dizOMaterial() {
        Map<String, Object> lote =
                ((List<Map<String, Object>>) pesquisar("?busca=COLA-1").get("itens")).get(0);

        assertThat(lote).containsEntry("materialDescricao", "Cola");
        assertThat((String) lote.get("materialCodigo")).isNotBlank();
    }

    @Test
    @DisplayName("o lote de produção diz o código da ordem; o de compra, não")
    void dizAOrdem() {
        assertThat(primeiro(loteDeProducao)).containsEntry("ordemProducaoCodigo", CODIGO_DA_ORDEM);
        assertThat(primeiro("COLA-1")).containsEntry("ordemProducaoCodigo", null);
    }

    @Test
    @DisplayName("% digitado é texto comum, não curinga")
    void buscaSemCuringa() {
        assertThat(numeros(pesquisar("?busca=%25"))).isEmpty();
    }

    @Test
    @DisplayName("tamanho acima do máximo é corrigido: ninguém pede todos os registros")
    void tamanhoLimitado() {
        assertThat(pesquisar("?tamanho=100000")).containsEntry("tamanho", 100);
    }

    @Test
    @DisplayName("sem login é 401; sem a permissão de estoque é 403")
    void permissao() {
        assertThat(rest.getForEntity(PESQUISA, String.class).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);

        String perfil = (String) rest.exchange(
                        "/api/v1/acessos/perfis",
                        HttpMethod.POST,
                        comToken(
                                token,
                                Map.of(
                                        "nome",
                                        "Só ordens",
                                        "descricao",
                                        "",
                                        "permissoes",
                                        List.of("ORDEM_VISUALIZAR"))),
                        Map.class)
                .getBody()
                .get("id");
        rest.postForEntity(
                "/api/v1/acessos/usuarios",
                comToken(
                        token,
                        Map.of(
                                "nome",
                                "Operador",
                                "email",
                                "operador@pcp.com",
                                "senhaProvisoria",
                                SENHA,
                                "perfilId",
                                perfil)),
                Map.class);
        rest.exchange(
                "/api/v1/acessos/minha-senha",
                HttpMethod.PUT,
                comToken(login("operador@pcp.com", SENHA), Map.of("senhaAtual", SENHA, "novaSenha", SENHA + "!nova")),
                Void.class);
        String semPermissao = login("operador@pcp.com", SENHA + "!nova");

        assertThat(rest.exchange(PESQUISA, HttpMethod.GET, comToken(semPermissao, null), String.class)
                        .getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(statusDaBusca(semPermissao, tinta)).isEqualTo(HttpStatus.FORBIDDEN);
    }

    private HttpStatusCode statusDaBusca(String quem, String materialId) {
        return rest.exchange(ESTOQUE + materialId, HttpMethod.GET, comToken(quem, null), String.class)
                .getStatusCode();
    }

    /** Uma ordem do começo ao fim, com 2 kg do lote ACO-2; devolve o número do lote que ela gerou. */
    private String produzirLote() {
        String viga = material("Viga", "PRODUTO_ACABADO");
        String lista = idDe(rest.postForEntity(
                "/api/v1/listas-tecnicas",
                comToken(
                        token,
                        Map.of(
                                "materialId",
                                viga,
                                "versao",
                                "v1",
                                "itens",
                                List.of(Map.of(
                                        "materialComponenteId",
                                        aco,
                                        "quantidadePlanejada",
                                        1,
                                        "unidadeDeMedida",
                                        "kg")))),
                Void.class));
        rest.exchange(
                "/api/v1/listas-tecnicas/" + lista + "/ativar", HttpMethod.PATCH, comToken(token, null), Void.class);
        String ordem = ORDENS + "/"
                + idDe(rest.postForEntity(
                        ORDENS,
                        comToken(
                                token,
                                Map.of(
                                        "codigo",
                                        CODIGO_DA_ORDEM,
                                        "materialId",
                                        viga,
                                        "listaTecnicaId",
                                        lista,
                                        "centroDeTrabalho",
                                        "Usinagem CNC",
                                        "quantidade",
                                        2,
                                        "inicioPlanejado",
                                        HOJE.toString(),
                                        "fimPlanejado",
                                        HOJE.plusDays(1).toString())),
                        Void.class));
        for (String status : List.of("LIBERADA", "EM_PRODUCAO")) {
            rest.exchange(ordem + "/status", HttpMethod.PATCH, comToken(token, Map.of("status", status)), Void.class);
        }
        String consumo = (String) lista(ordem + "/consumos").get(0).get("id");
        rest.exchange(
                ordem + "/consumos/" + consumo,
                HttpMethod.PATCH,
                comToken(
                        token,
                        Map.of(
                                "quantidadeConsumida",
                                2,
                                "alocacoes",
                                List.of(Map.of("loteId", primeiro("ACO-2").get("id"), "quantidade", 2)))),
                Void.class);
        Map<String, Object> conclusao = rest.exchange(
                        ordem + "/concluir",
                        HttpMethod.POST,
                        comToken(
                                token,
                                Map.of(
                                        "quantidadeProduzida",
                                        2,
                                        "dataFabricacao",
                                        HOJE.toString(),
                                        "dataValidade",
                                        HOJE.plusYears(1).toString())),
                        Map.class)
                .getBody();
        return (String) ((Map<String, Object>) conclusao.get("lote")).get("numeroLote");
    }

    private static String idDe(ResponseEntity<Void> criado) {
        String caminho = criado.getHeaders().getLocation().getPath();
        return caminho.substring(caminho.lastIndexOf('/') + 1);
    }

    private Map<String, Object> pesquisar(String parametros) {
        ResponseEntity<Map> resposta =
                rest.exchange(PESQUISA + parametros, HttpMethod.GET, comToken(token, null), Map.class);
        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.OK);
        return resposta.getBody();
    }

    private Map<String, Object> primeiro(String numero) {
        return ((List<Map<String, Object>>) pesquisar("?busca=" + numero).get("itens")).get(0);
    }

    private Map<String, Object> obter(String caminho) {
        return rest.exchange(caminho, HttpMethod.GET, comToken(token, null), Map.class)
                .getBody();
    }

    private List<Map<String, Object>> lista(String caminho) {
        return rest.exchange(caminho, HttpMethod.GET, comToken(token, null), List.class)
                .getBody();
    }

    private static Object statusDe(String numero, List<Map<String, Object>> lotes) {
        return lotes.stream()
                .filter(l -> numero.equals(l.get("numeroLote")))
                .findFirst()
                .orElseThrow()
                .get("status");
    }

    private static List<String> numeros(Map<String, Object> pagina) {
        return ((List<Map<String, Object>>) pagina.get("itens"))
                .stream().map(l -> (String) l.get("numeroLote")).toList();
    }

    private static Map<String, Object> item(String materialId, String numero, LocalDate validade) {
        return Map.of(
                "materialId",
                materialId,
                "quantidade",
                10,
                "numeroLote",
                numero,
                "dataFabricacao",
                "2026-07-01",
                "dataValidade",
                validade.toString());
    }

    private static Map<String, Object> item(String materialId, String numero) {
        return item(materialId, numero, LocalDate.of(2031, 1, 1));
    }

    private String material(String descricao) {
        return material(descricao, "MATERIA_PRIMA");
    }

    private String material(String descricao, String tipo) {
        ResponseEntity<Void> resposta = rest.postForEntity(
                "/api/v1/materiais",
                comToken(token, Map.of("descricao", descricao, "tipo", tipo, "unidadeDeMedida", "kg")),
                Void.class);
        return idDe(resposta);
    }

    private String login(String email, String senha) {
        HttpHeaders cabecalhos = new HttpHeaders();
        cabecalhos.setContentType(MediaType.APPLICATION_JSON);
        return (String) rest.postForEntity(
                        "/api/v1/auth/login",
                        new HttpEntity<>(Map.of("email", email, "senha", senha), cabecalhos),
                        Map.class)
                .getBody()
                .get("token");
    }

    private static HttpEntity<Object> comToken(String token, Object corpo) {
        HttpHeaders cabecalhos = new HttpHeaders();
        cabecalhos.setContentType(MediaType.APPLICATION_JSON);
        cabecalhos.setBearerAuth(token);
        return new HttpEntity<>(corpo, cabecalhos);
    }
}
