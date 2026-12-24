package com.krsoliveira.pcp.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.krsoliveira.pcp.ApiDeTeste;
import com.krsoliveira.pcp.BancoDeTesteIsolado;
import com.krsoliveira.pcp.ComApiDeTeste;
import com.krsoliveira.pcp.ComFornecedoresDeTeste;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

/** A nota fiscal só aceita fornecedor cadastrado e ativo, também quando ele muda no meio do lançamento. */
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
@ComFornecedoresDeTeste
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@SuppressWarnings({"unchecked", "rawtypes"})
@ComApiDeTeste
class FornecedorDaNotaApiTest {

    @Autowired
    private ApiDeTeste rest;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private TransactionTemplate transacao;

    private String token;
    private String aco;

    @BeforeAll
    void prepararMassa() {
        token = (String) rest.postForEntity(
                        "/api/v1/auth/login", Map.of("email", "admin@pcp.com", "senha", "Senha@123"), Map.class)
                .getBody()
                .get("token");
        String caminho = rest.postForEntity(
                        "/api/v1/materiais",
                        comAuth(Map.of("descricao", "Aço", "tipo", "MATERIA_PRIMA", "unidadeDeMedida", "kg")),
                        Void.class)
                .getHeaders()
                .getLocation()
                .getPath();
        aco = caminho.substring(caminho.lastIndexOf('/') + 1);
    }

    @Test
    @DisplayName("CA-04: fornecedor não cadastrado recebe 422, e nem nota nem lote são gravados")
    void fornecedorNaoCadastrado() {
        ResponseEntity<Map> resposta = lancar("Aços Brazil", "NF-X");

        assertThat(resposta.getStatusCode().value()).isEqualTo(422);
        assertThat(resposta.getBody()).containsEntry("detail", "O fornecedor \"Aços Brazil\" não está cadastrado.");
        assertThat(gravados("NF-X")).isZero();
    }

    @Test
    @DisplayName("CA-06: o lançamento espera quem está desativando o fornecedor e é recusado, sem erro 500")
    void lancamentoEsperaADesativacao() throws Exception {
        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            Future<Integer> lancamento = transacao.execute(status -> {
                jdbc.update("UPDATE fornecedor SET ativo = FALSE WHERE nome = 'Metais Sul'");
                Future<Integer> pedido = pool.submit(
                        () -> lancar("Metais Sul", "NF-Y").getStatusCode().value());
                assertThatThrownBy(() -> pedido.get(1, TimeUnit.SECONDS)).isInstanceOf(TimeoutException.class);
                return pedido;
            });

            assertThat(lancamento.get(10, TimeUnit.SECONDS)).isEqualTo(422);
            assertThat(gravados("NF-Y")).isZero();
        } finally {
            pool.shutdown();
        }
    }

    private int gravados(String nota) {
        return jdbc.queryForObject(
                "SELECT (SELECT count(*) FROM nota_fiscal_entrada WHERE numero = ?)"
                        + " + (SELECT count(*) FROM lote WHERE nota_fiscal = ?)",
                Integer.class,
                nota,
                nota);
    }

    private ResponseEntity<Map> lancar(String fornecedor, String numero) {
        return rest.postForEntity(
                "/api/v1/notas-fiscais",
                comAuth(Map.of(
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
                                "L-" + numero,
                                "dataFabricacao",
                                "2026-07-01",
                                "dataValidade",
                                "2027-07-01")))),
                Map.class);
    }

    private HttpEntity<Object> comAuth(Object corpo) {
        HttpHeaders cabecalhos = new HttpHeaders();
        cabecalhos.setBearerAuth(token);
        return new HttpEntity<>(corpo, cabecalhos);
    }
}
