package com.krsoliveira.pcp.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.krsoliveira.pcp.ApiDeTeste;
import com.krsoliveira.pcp.BancoDeTesteIsolado;
import com.krsoliveira.pcp.ComApiDeTeste;
import com.krsoliveira.pcp.ComFornecedoresDeTeste;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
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
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Estorno de consumo (ADR-0041) de ponta a ponta, com PostgreSQL real: genealogia, restrição de unicidade ao relançar,
 * volta atrás da transação e estornos simultâneos. Cada teste cria os próprios lotes.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "app.admin.nome=Administrador de Teste",
            "app.admin.email=admin@pcp.com",
            "app.admin.senha=Senha@123",
            "pcp.seguranca.rate-limit.login=1000",
            "pcp.seguranca.rate-limit.registrar=1000",
            "pcp.seguranca.rate-limit.trocar-senha=1000"
        })
@BancoDeTesteIsolado
@ComFornecedoresDeTeste
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@SuppressWarnings({"unchecked", "rawtypes"})
@ComApiDeTeste
class EstornoDeConsumoApiTest {

    private static final String ORDENS = "/api/v1/ordens-producao";
    private static final String SENHA = "Senha@123";
    private static final String MOTIVO = "Lote trocado";
    private static final int REPETICOES = 5;

    @Autowired
    private ApiDeTeste rest;

    @Autowired
    private JdbcTemplate jdbc;

    private String token;
    private String aco;
    private String cola;
    private String produto;
    private String lista;
    private int sequencia = 0;

    @BeforeAll
    void prepararMassa() {
        token = login("admin@pcp.com", SENHA);
        aco = material("Aço", "MATERIA_PRIMA", "kg");
        cola = material("Cola", "MATERIA_PRIMA", "kg");
        produto = material("Viga", "PRODUTO_ACABADO", "un");
        lista = idDe(rest.postForEntity(
                "/api/v1/listas-tecnicas",
                comAuth(Map.of(
                        "materialId",
                        produto,
                        "versao",
                        "v1",
                        "itens",
                        List.of(Map.of(
                                "materialComponenteId", aco, "quantidadePlanejada", 8, "unidadeDeMedida", "kg")))),
                Void.class));
        rest.exchange("/api/v1/listas-tecnicas/" + lista + "/ativar", HttpMethod.PATCH, comAuth(null), Void.class);
    }

    @Test
    @DisplayName(
            "CA-01, CA-04 e CA-10: devolve 80 kg, deixa a linha pendente, registra na trilha e aceita relançar o mesmo lote")
    void estornaERelanca() {
        String lote = novoLote(aco, 80);
        String ordem = ordemEmProducao();
        String consumo = consumoDe(ordem, aco);
        registrar(ordem, consumo, Map.of(lote, 80));
        assertThat(lote(lote)).containsEntry("status", "CONSUMIDO");

        assertThat(estornar(token, ordem, consumo, MOTIVO).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        assertThat(saldo(lote)).isEqualByComparingTo("80");
        assertThat(lote(lote)).containsEntry("status", "DISPONIVEL");
        assertThat(consumosDa(ordem))
                .singleElement()
                .satisfies(c ->
                        assertThat(c).containsEntry("registrado", false).containsEntry("quantidadeConsumida", null));

        Map<String, Object> daOrdem = evento("ORDEM_PRODUCAO", ordem, "CONSUMO_ESTORNADO");
        assertThat(daOrdem).containsEntry("usuario", "admin@pcp.com");
        assertThat(daOrdem.get("ocorridoEm")).isNotNull();
        assertThat((Map<String, Object>) daOrdem.get("detalhes")).containsEntry("motivo", MOTIVO);
        assertThat((Map<String, Object>) evento("LOTE", lote, "LOTE_ESTORNADO").get("detalhes"))
                .containsEntry("saldo", Map.of("de", "0", "para", "80"))
                .containsEntry("status", Map.of("de", "CONSUMIDO", "para", "DISPONIVEL"));

        registrar(ordem, consumo, Map.of(lote, 80));
        assertThat(saldo(lote)).isEqualByComparingTo("0");
    }

    @Test
    @DisplayName("CA-05 e CA-07: com a linha estornada a ordem não conclui, e a pendente não é estornada de novo")
    void linhaPendente() {
        String lote = novoLote(aco, 100);
        String ordem = ordemEmProducao();
        String consumo = consumoDe(ordem, aco);
        registrar(ordem, consumo, Map.of(lote, 80));
        assertThat(estornar(token, ordem, consumo, MOTIVO).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        assertThat(concluir(ordem)).isEqualTo(422);
        assertThat(estornar(token, ordem, consumo, MOTIVO).getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(saldo(lote)).isEqualByComparingTo("100");
    }

    @Test
    @DisplayName("CA-07: ordem concluída recusa o estorno e mantém o saldo e a genealogia")
    void ordemConcluida() {
        String lote = novoLote(aco, 100);
        String ordem = ordemEmProducao();
        String consumo = consumoDe(ordem, aco);
        registrar(ordem, consumo, Map.of(lote, 80));
        assertThat(concluir(ordem)).isEqualTo(200);

        assertThat(estornar(token, ordem, consumo, MOTIVO).getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);

        assertThat(saldo(lote)).isEqualByComparingTo("20");
        assertThat(destinos(lote)).hasSize(1);
    }

    @Test
    @DisplayName("CA-06: o item não planejado sai da ordem e pode ser adicionado de novo")
    void itemNaoPlanejado() {
        String lote = novoLote(cola, 10);
        String ordem = ordemEmProducao();
        assertThat(adicionar(ordem, cola, lote, 4)).isEqualTo(201);
        String item = consumoDe(ordem, cola);

        assertThat(estornar(token, ordem, item, MOTIVO).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        assertThat(consumosDa(ordem)).extracting(c -> c.get("materialId")).containsExactly(aco);
        assertThat(saldo(lote)).isEqualByComparingTo("10");
        assertThat(adicionar(ordem, cola, lote, 3)).isEqualTo(201);
    }

    @Test
    @DisplayName("CA-08: consumo de outra ordem, consumo inexistente e ordem inexistente respondem 404")
    void naoEncontrado() {
        String lote = novoLote(aco, 100);
        String ordem = ordemEmProducao();
        String consumo = consumoDe(ordem, aco);
        registrar(ordem, consumo, Map.of(lote, 80));

        assertThat(estornar(token, ordemEmProducao(), consumo, MOTIVO).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(estornar(token, ordem, UUID.randomUUID().toString(), MOTIVO).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(estornar(token, UUID.randomUUID().toString(), consumo, MOTIVO)
                        .getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(saldo(lote)).isEqualByComparingTo("20");
    }

    @Test
    @DisplayName("CA-09: motivo vazio ou com mais de 500 caracteres responde 400")
    void motivoInvalido() {
        String ordem = ordemEmProducao();
        String consumo = consumoDe(ordem, aco);

        assertThat(estornar(token, ordem, consumo, "   ").getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(estornar(token, ordem, consumo, "x".repeat(501)).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("CA-11: falha no último lote desfaz tudo: nenhum saldo muda e a linha continua registrada")
    void tudoOuNada() {
        List<String> lotes = List.of(novoLote(aco, 50), novoLote(aco, 50)).stream()
                .sorted(Comparator.comparing(UUID::fromString))
                .toList();
        String primeiro = lotes.get(0);
        String ultimo = lotes.get(1);
        String ordem = ordemEmProducao();
        String consumo = consumoDe(ordem, aco);
        registrar(ordem, consumo, Map.of(primeiro, 40, ultimo, 40));
        // Saldo inconsistente de propósito: a devolução passaria da quantidade inicial, e o domínio recusa.
        jdbc.update("UPDATE lote SET saldo = 50 WHERE id = ?::uuid", ultimo);

        assertThat(estornar(token, ordem, consumo, MOTIVO).getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);

        assertThat(saldo(primeiro))
                .as("o primeiro lote já tinha recebido o saldo")
                .isEqualByComparingTo("10");
        assertThat(consumosDa(ordem))
                .singleElement()
                .satisfies(c -> assertThat(c).containsEntry("registrado", true));
        assertThat(destinos(primeiro)).hasSize(1);
        assertThat(eventos("LOTE", primeiro, "LOTE_ESTORNADO")).isEmpty();
    }

    @RepeatedTest(REPETICOES)
    @DisplayName("CA-12: dois estornos simultâneos: um vale, o outro recebe 422, e o saldo volta uma vez só")
    void estornosSimultaneos() throws Exception {
        String lote = novoLote(aco, 200);
        String outraOrdem = ordemEmProducao();
        registrar(outraOrdem, consumoDe(outraOrdem, aco), Map.of(lote, 80));
        String ordem = ordemEmProducao();
        String consumo = consumoDe(ordem, aco);
        registrar(ordem, consumo, Map.of(lote, 80));
        Supplier<Integer> chamada =
                () -> estornar(token, ordem, consumo, MOTIVO).getStatusCode().value();

        assertThat(emParalelo(chamada, chamada)).containsExactlyInAnyOrder(204, 422);

        assertThat(saldo(lote)).as("200 - 80 da outra ordem").isEqualByComparingTo("120");
        assertThat(eventos("LOTE", lote, "LOTE_ESTORNADO")).hasSize(1);
    }

    @RepeatedTest(REPETICOES)
    @DisplayName("estornar enquanto conclui: só uma operação vale, e o saldo acompanha a que venceu")
    void estornoContraConclusao() throws Exception {
        String lote = novoLote(aco, 100);
        String ordem = ordemEmProducao();
        String consumo = consumoDe(ordem, aco);
        registrar(ordem, consumo, Map.of(lote, 80));

        List<Integer> respostas = emParalelo(
                () -> estornar(token, ordem, consumo, MOTIVO).getStatusCode().value(), () -> concluir(ordem));

        assertThat(respostas).isIn(List.of(204, 422), List.of(422, 200));
        assertThat(saldo(lote)).isEqualByComparingTo(respostas.get(0) == 204 ? "100" : "20");
    }

    @Test
    @DisplayName("CA-13: sem token 401; com CONSUMO_REGISTRAR mas sem CONSUMO_ESTORNAR 403; com ela 204")
    void permissoes() {
        String lote = novoLote(aco, 100);
        String ordem = ordemEmProducao();
        String consumo = consumoDe(ordem, aco);
        registrar(ordem, consumo, Map.of(lote, 80));

        assertThat(rest.postForEntity(
                                ORDENS + "/" + ordem + "/consumos/" + consumo + "/estorno",
                                new HttpEntity<>(Map.of("motivo", MOTIVO), jsonSemAuth()),
                                Map.class)
                        .getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        String registra =
                usuarioComPerfil("registra@pcp.com", perfil("Só registra", "CONSUMO_REGISTRAR", "CONSUMO_VISUALIZAR"));
        assertThat(estornar(registra, ordem, consumo, MOTIVO).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(saldo(lote)).isEqualByComparingTo("20");
        String estorna = usuarioComPerfil("estorna@pcp.com", perfil("Só estorna", "CONSUMO_ESTORNAR"));
        assertThat(estornar(estorna, ordem, consumo, MOTIVO).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
    }

    @Test
    @DisplayName("CA-14: o uso estornado sai da rastreabilidade do lote")
    void rastreabilidade() {
        String lote = novoLote(aco, 100);
        String ordem = ordemEmProducao();
        String consumo = consumoDe(ordem, aco);
        registrar(ordem, consumo, Map.of(lote, 80));
        assertThat(destinos(lote)).hasSize(1);

        assertThat(estornar(token, ordem, consumo, MOTIVO).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        assertThat(destinos(lote)).isEmpty();
    }

    @Test
    @DisplayName(
            "CA-15: lista os lotes do consumo e quanto volta a cada um; pendente vem vazia, e outra ordem responde 404")
    void lotesDoConsumo() {
        String primeiro = novoLote(aco, 30);
        String segundo = novoLote(aco, 100);
        String ordem = ordemEmProducao();
        String consumo = consumoDe(ordem, aco);
        assertThat(lotesDo(token, ordem, consumo, List.class).getBody()).isEmpty();
        registrar(ordem, consumo, Map.of(primeiro, 30, segundo, 50));

        List<Map<String, Object>> lotes =
                lotesDo(token, ordem, consumo, List.class).getBody();

        assertThat(lotes)
                .extracting(l -> l.get("loteId") + " " + ((Number) l.get("quantidade")).intValue() + " "
                        + l.get("unidadeDeMedida") + " " + l.get("status"))
                .containsExactlyInAnyOrder(primeiro + " 30 KG CONSUMIDO", segundo + " 50 KG DISPONIVEL");
        assertThat(lotesDo(token, ordemEmProducao(), consumo, Map.class).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    @DisplayName("CA-15: os lotes do consumo exigem login e CONSUMO_ESTORNAR")
    void permissoesDosLotes() {
        String ordem = ordemEmProducao();
        String consumo = consumoDe(ordem, aco);

        assertThat(rest.exchange(
                                caminhoDosLotes(ordem, consumo),
                                HttpMethod.GET,
                                new HttpEntity<>(jsonSemAuth()),
                                Map.class)
                        .getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        String consulta =
                usuarioComPerfil("consulta-lotes@pcp.com", perfil("Consulta sem estorno", "CONSUMO_VISUALIZAR"));
        assertThat(lotesDo(consulta, ordem, consumo, Map.class).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        String estorna = usuarioComPerfil("estorna-lotes@pcp.com", perfil("Estorna e vê lotes", "CONSUMO_ESTORNAR"));
        assertThat(lotesDo(estorna, ordem, consumo, List.class).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    // ------------------------------------------------------------------ apoio

    private static String caminhoDosLotes(String ordem, String consumo) {
        return ORDENS + "/" + ordem + "/consumos/" + consumo + "/lotes";
    }

    private <R> ResponseEntity<R> lotesDo(String tokenDoUsuario, String ordem, String consumo, Class<R> tipo) {
        return rest.exchange(caminhoDosLotes(ordem, consumo), HttpMethod.GET, comToken(tokenDoUsuario, null), tipo);
    }

    private ResponseEntity<Map> estornar(String tokenDoUsuario, String ordem, String consumo, String motivo) {
        return rest.exchange(
                ORDENS + "/" + ordem + "/consumos/" + consumo + "/estorno",
                HttpMethod.POST,
                comToken(tokenDoUsuario, Map.of("motivo", motivo)),
                Map.class);
    }

    /** Registra os 80 kg planejados, divididos pelos lotes informados. */
    private void registrar(String ordem, String consumo, Map<String, Integer> porLote) {
        ResponseEntity<Map> resposta = rest.exchange(
                ORDENS + "/" + ordem + "/consumos/" + consumo,
                HttpMethod.PATCH,
                comAuth(Map.of(
                        "quantidadeConsumida",
                        80,
                        "alocacoes",
                        porLote.entrySet().stream()
                                .map(e -> Map.of("loteId", e.getKey(), "quantidade", e.getValue()))
                                .toList())),
                Map.class);
        assertThat(resposta.getStatusCode())
                .as(String.valueOf(resposta.getBody()))
                .isEqualTo(HttpStatus.OK);
    }

    private int adicionar(String ordem, String materialId, String lote, int quantidade) {
        return rest.postForEntity(
                        ORDENS + "/" + ordem + "/consumos",
                        comAuth(Map.of(
                                "materialId",
                                materialId,
                                "quantidadeConsumida",
                                quantidade,
                                "justificativa",
                                "Faltou na lista",
                                "alocacoes",
                                List.of(Map.of("loteId", lote, "quantidade", quantidade)))),
                        Map.class)
                .getStatusCode()
                .value();
    }

    private int concluir(String ordem) {
        Map<String, Object> corpo = Map.of(
                "quantidadeProduzida",
                10,
                "dataFabricacao",
                LocalDate.now().toString(),
                "dataValidade",
                LocalDate.now().plusYears(1).toString());
        return rest.exchange(ORDENS + "/" + ordem + "/concluir", HttpMethod.POST, comAuth(corpo), String.class)
                .getStatusCode()
                .value();
    }

    private String consumoDe(String ordem, String materialId) {
        return consumosDa(ordem).stream()
                .filter(c -> materialId.equals(c.get("materialId")))
                .map(c -> (String) c.get("id"))
                .findFirst()
                .orElseThrow();
    }

    private List<Map<String, Object>> consumosDa(String ordem) {
        return rest.exchange(ORDENS + "/" + ordem + "/consumos", HttpMethod.GET, comAuth(null), List.class)
                .getBody();
    }

    private String novoLote(String materialId, int quantidade) {
        String numero = "L-EST-" + (++sequencia);
        assertThat(rest.postForEntity(
                                "/api/v1/notas-fiscais",
                                comAuth(Map.of(
                                        "fornecedor",
                                        "Fornecedor",
                                        "numero",
                                        "NF-EST-" + sequencia,
                                        "dataEmissao",
                                        "2026-08-01",
                                        "dataRecebimento",
                                        "2026-08-02",
                                        "itens",
                                        List.of(Map.of(
                                                "materialId",
                                                materialId,
                                                "quantidade",
                                                quantidade,
                                                "numeroLote",
                                                numero,
                                                "dataFabricacao",
                                                "2026-07-01",
                                                "dataValidade",
                                                LocalDate.now().plusYears(3).toString())))),
                                String.class)
                        .getStatusCode())
                .isEqualTo(HttpStatus.CREATED);
        return jdbc.queryForObject("SELECT id::text FROM lote WHERE numero_lote = ?", String.class, numero);
    }

    private Map<String, Object> lote(String id) {
        return rest.exchange("/api/v1/lotes/" + id, HttpMethod.GET, comAuth(null), Map.class)
                .getBody();
    }

    private BigDecimal saldo(String lote) {
        return new BigDecimal(String.valueOf(lote(lote).get("saldo")));
    }

    private List<Map<String, Object>> destinos(String lote) {
        return (List<Map<String, Object>>)
                rest.exchange("/api/v1/lotes/" + lote + "/rastreabilidade", HttpMethod.GET, comAuth(null), Map.class)
                        .getBody()
                        .get("destinos");
    }

    private Map<String, Object> evento(String tipo, String id, String acao) {
        List<Map<String, Object>> eventos = eventos(tipo, id, acao);
        assertThat(eventos).hasSize(1);
        return eventos.get(0);
    }

    private List<Map<String, Object>> eventos(String tipo, String id, String acao) {
        return (List<Map<String, Object>>) rest.exchange(
                        "/api/v1/auditoria/eventos?tipoEntidade=" + tipo + "&entidadeId=" + id + "&acao=" + acao,
                        HttpMethod.GET,
                        comAuth(null),
                        Map.class)
                .getBody()
                .get("itens");
    }

    private List<Integer> emParalelo(Supplier<Integer> primeira, Supplier<Integer> segunda) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            CountDownLatch largada = new CountDownLatch(1);
            List<Future<Integer>> futuros = new ArrayList<>();
            for (Supplier<Integer> chamada : List.of(primeira, segunda)) {
                futuros.add(pool.submit(() -> {
                    largada.await();
                    return chamada.get();
                }));
            }
            largada.countDown();
            return List.of(
                    futuros.get(0).get(30, TimeUnit.SECONDS), futuros.get(1).get(30, TimeUnit.SECONDS));
        } finally {
            pool.shutdownNow();
        }
    }

    private String perfil(String nome, String... permissoes) {
        return idDe(rest.postForEntity(
                "/api/v1/acessos/perfis",
                comAuth(Map.of("nome", nome, "descricao", "", "permissoes", List.of(permissoes))),
                Map.class));
    }

    private String usuarioComPerfil(String email, String perfilId) {
        rest.postForEntity(
                "/api/v1/acessos/usuarios",
                comAuth(Map.of("nome", "Operador", "email", email, "senhaProvisoria", SENHA, "perfilId", perfilId)),
                Map.class);
        String provisorio = login(email, SENHA);
        rest.exchange(
                "/api/v1/acessos/minha-senha",
                HttpMethod.PUT,
                comToken(provisorio, Map.of("senhaAtual", SENHA, "novaSenha", SENHA + "!nova")),
                Void.class);
        return login(email, SENHA + "!nova");
    }

    private String ordemEmProducao() {
        String ordem = criarOrdem();
        avancar(ordem, "LIBERADA");
        avancar(ordem, "EM_PRODUCAO");
        return ordem;
    }

    private String criarOrdem() {
        ResponseEntity<Map> resposta = rest.postForEntity(
                ORDENS,
                comAuth(Map.of(
                        "codigo",
                        "OP-EST-" + (++sequencia),
                        "materialId",
                        produto,
                        "listaTecnicaId",
                        lista,
                        "centroDeTrabalho",
                        "Usinagem CNC",
                        "quantidade",
                        10,
                        "inicioPlanejado",
                        LocalDate.now().toString(),
                        "fimPlanejado",
                        LocalDate.now().plusDays(10).toString())),
                Map.class);
        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return (String) resposta.getBody().get("id");
    }

    private void avancar(String ordemId, String status) {
        assertThat(rest.exchange(
                                ORDENS + "/" + ordemId + "/status",
                                HttpMethod.PATCH,
                                comAuth(Map.of("status", status)),
                                Map.class)
                        .getStatusCode())
                .as("avançar para " + status)
                .isEqualTo(HttpStatus.OK);
    }

    private String login(String email, String senha) {
        return (String) rest.postForEntity(
                        "/api/v1/auth/login",
                        new HttpEntity<>(Map.of("email", email, "senha", senha), jsonSemAuth()),
                        Map.class)
                .getBody()
                .get("token");
    }

    private String material(String descricao, String tipo, String unidade) {
        return idDe(rest.postForEntity(
                "/api/v1/materiais",
                comAuth(Map.of("descricao", descricao, "tipo", tipo, "unidadeDeMedida", unidade)),
                Void.class));
    }

    private static String idDe(ResponseEntity<?> resposta) {
        if (resposta.getHeaders().getLocation() != null) {
            String location = resposta.getHeaders().getLocation().toString();
            return location.substring(location.lastIndexOf('/') + 1);
        }
        return (String) ((Map<String, Object>) resposta.getBody()).get("id");
    }

    private HttpEntity<Object> comAuth(Object corpo) {
        return comToken(token, corpo);
    }

    private static HttpEntity<Object> comToken(String tokenDoUsuario, Object corpo) {
        HttpHeaders headers = jsonSemAuth();
        headers.setBearerAuth(tokenDoUsuario);
        return new HttpEntity<>(corpo, headers);
    }

    private static HttpHeaders jsonSemAuth() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return headers;
    }
}
