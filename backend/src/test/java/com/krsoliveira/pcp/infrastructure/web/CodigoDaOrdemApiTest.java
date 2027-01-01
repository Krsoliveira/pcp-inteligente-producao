package com.krsoliveira.pcp.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.krsoliveira.pcp.ApiDeTeste;
import com.krsoliveira.pcp.BancoDeTesteIsolado;
import com.krsoliveira.pcp.ComApiDeTeste;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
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

/**
 * Código automático da ordem (ADR-0042) com PostgreSQL real: o contador, a transação e os bloqueios são do banco, e só
 * ele mostra repetição, buraco ou corrida.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "app.admin.nome=Administrador de Teste",
            "app.admin.email=admin@pcp.com",
            "app.admin.senha=Senha@123",
            "pcp.seguranca.rate-limit.login=1000"
        })
@BancoDeTesteIsolado
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@SuppressWarnings({"unchecked", "rawtypes"})
@ComApiDeTeste
class CodigoDaOrdemApiTest {

    private static final int REPETICOES = 5;
    private static final int CRIACOES_SIMULTANEAS = 10;
    private static final String ORDENS = "/api/v1/ordens-producao";
    private static final String TIPOS = "/api/v1/tipos-ordem";

    @Autowired
    private ApiDeTeste rest;

    private String token;
    private String produto;
    private String lista;
    private String listaQueEstoura;
    private int sequencia = 0;

    @BeforeAll
    void prepararMassa() {
        token = (String) rest.postForEntity(
                        "/api/v1/auth/login",
                        new HttpEntity<>(Map.of("email", "admin@pcp.com", "senha", "Senha@123"), json()),
                        Map.class)
                .getBody()
                .get("token");
        String aco = material("Aço", "MATERIA_PRIMA");
        produto = material("Viga", "PRODUTO_ACABADO");
        lista = listaAtiva(aco, "v1", 1);
        listaQueEstoura = listaAtiva(aco, "v2", 99_999_999);
    }

    @RepeatedTest(REPETICOES)
    @DisplayName("CA-03: 10 criações simultâneas do mesmo tipo recebem 10 números seguidos, sem repetição nem erro")
    void criacoesSimultaneas() throws Exception {
        String sigla = novaSigla();
        String tipo = tipo(sigla);

        List<String> codigos = emParalelo(Collections.nCopies(CRIACOES_SIMULTANEAS, () -> codigoCriado(tipo)));

        assertThat(codigos)
                .containsExactlyInAnyOrderElementsOf(IntStream.rangeClosed(1, CRIACOES_SIMULTANEAS)
                        .mapToObj(n -> "%s-%06d".formatted(sigla, n))
                        .toList());
    }

    @Test
    @DisplayName("CA-04: criação que falha depois de gerar o número não o gasta")
    void falhaNaoGastaNumero() {
        String sigla = novaSigla();
        String tipo = tipo(sigla);

        // A ordem já tem código quando a projeção do consumo passa do limite da coluna.
        assertThat(criar(null, tipo, listaQueEstoura, Integer.MAX_VALUE)
                        .getStatusCode()
                        .is2xxSuccessful())
                .isFalse();

        assertThat(codigoCriado(tipo)).isEqualTo(sigla + "-000001");
    }

    @RepeatedTest(REPETICOES)
    @DisplayName("CA-08: trocar a sigla durante a primeira criação nunca deixa a ordem com sigla diferente da do tipo")
    void trocaDaSiglaContraCriacao() throws Exception {
        String tipo = tipo(novaSigla());
        String outra = novaSigla();

        List<String> respostas = emParalelo(List.of(() -> codigoCriado(tipo), () -> trocarSigla(tipo, outra)));

        String siglaFinal = (String) rest.exchange(TIPOS + "/" + tipo, HttpMethod.GET, comAuth(null), Map.class)
                .getBody()
                .get("sigla");
        assertThat(respostas.get(0)).isEqualTo(siglaFinal + "-000001");
        assertThat(respostas.get(1)).isEqualTo(siglaFinal.equals(outra) ? "200" : "422");
    }

    @Test
    @DisplayName("CA-11: código enviado continua valendo, e repetido responde 409")
    void codigoEnviado() {
        ResponseEntity<Map> criada = criar("MEU-CODIGO", null, lista, 1);

        assertThat(criada.getBody()).containsEntry("codigo", "MEU-CODIGO");
        assertThat(criar("MEU-CODIGO", null, lista, 1).getStatusCode().value()).isEqualTo(409);
    }

    // ------------------------------------------------------------------ apoio

    private List<String> emParalelo(List<Callable<String>> chamadas) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(chamadas.size());
        try {
            CountDownLatch largada = new CountDownLatch(1);
            List<Future<String>> futuros = new ArrayList<>();
            for (Callable<String> chamada : chamadas) {
                futuros.add(pool.submit(() -> {
                    largada.await();
                    return chamada.call();
                }));
            }
            largada.countDown();
            List<String> respostas = new ArrayList<>();
            for (Future<String> futuro : futuros) {
                respostas.add(futuro.get());
            }
            return respostas;
        } finally {
            pool.shutdown();
        }
    }

    /** TA, TB, TC...: uma sigla nova por cenário. */
    private String novaSigla() {
        return "T" + (char) ('A' + sequencia++);
    }

    private String tipo(String sigla) {
        return (String) rest.postForEntity(
                        TIPOS, comAuth(Map.of("nome", "Tipo " + sigla, "cor", "#1565c0", "sigla", sigla)), Map.class)
                .getBody()
                .get("id");
    }

    private String trocarSigla(String tipo, String sigla) {
        return String.valueOf(rest.exchange(
                        TIPOS + "/" + tipo,
                        HttpMethod.PUT,
                        comAuth(Map.of("nome", "Tipo " + tipo, "cor", "#1565c0", "sigla", sigla)),
                        String.class)
                .getStatusCode()
                .value());
    }

    private String codigoCriado(String tipo) {
        return (String) criar(null, tipo, lista, 1).getBody().get("codigo");
    }

    private ResponseEntity<Map> criar(String codigo, String tipo, String listaTecnica, int quantidade) {
        Map<String, Object> corpo = new HashMap<>(Map.of(
                "materialId",
                produto,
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
        corpo.put("codigo", codigo);
        corpo.put("tipoOrdemId", tipo);
        return rest.postForEntity(ORDENS, comAuth(corpo), Map.class);
    }

    private String listaAtiva(String componente, String versao, int quantidadePlanejada) {
        String id = idDe(rest.postForEntity(
                "/api/v1/listas-tecnicas",
                comAuth(Map.of(
                        "materialId",
                        produto,
                        "versao",
                        versao,
                        "itens",
                        List.of(Map.of(
                                "materialComponenteId",
                                componente,
                                "quantidadePlanejada",
                                quantidadePlanejada,
                                "unidadeDeMedida",
                                "un")))),
                Void.class));
        rest.exchange("/api/v1/listas-tecnicas/" + id + "/ativar", HttpMethod.PATCH, comAuth(null), Void.class);
        return id;
    }

    private String material(String descricao, String tipo) {
        return idDe(rest.postForEntity(
                "/api/v1/materiais",
                comAuth(Map.of("descricao", descricao, "tipo", tipo, "unidadeDeMedida", "un")),
                Void.class));
    }

    private static String idDe(ResponseEntity<?> resposta) {
        String caminho = resposta.getHeaders().getLocation().getPath();
        return caminho.substring(caminho.lastIndexOf('/') + 1);
    }

    private HttpEntity<Object> comAuth(Object corpo) {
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
