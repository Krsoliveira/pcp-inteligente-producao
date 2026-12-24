package com.krsoliveira.pcp.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.krsoliveira.pcp.BancoDeTesteIsolado;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/**
 * Login barrado pelo limite de tentativas não abre sessão, nem com a senha certa. Usa o HttpClient do JDK pelo mesmo
 * motivo de {@link RateLimitingIntegracaoTest}: outro cliente pode repetir a resposta 429.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"pcp.seguranca.rate-limit.login=1", "pcp.seguranca.rate-limit.registrar=1000"})
@BancoDeTesteIsolado
class SessaoComLimiteDeLoginApiTest {

    private static final String CREDENCIAIS = "\"email\":\"limite@teste.local\",\"senha\":\"Senha@12345\"";

    @LocalServerPort
    private int porta;

    private final HttpClient cliente = HttpClient.newHttpClient();

    @Test
    @DisplayName("CA-03: login barrado pelo limite de tentativas não encerra a sessão")
    void loginBarradoNaoEncerraSessao() throws Exception {
        enviar(para("/auth/registrar")
                .POST(HttpRequest.BodyPublishers.ofString("{\"nome\":\"Pessoa\"," + CREDENCIAIS + "}")));
        String token = login().body().replaceAll(".*\"token\":\"([^\"]+)\".*", "$1");

        assertThat(login().statusCode()).isEqualTo(429);

        assertThat(enviar(para("/acessos/eu")
                                .header("Authorization", "Bearer " + token)
                                .GET())
                        .statusCode())
                .isEqualTo(200);
    }

    private HttpResponse<String> login() throws Exception {
        return enviar(para("/auth/login").POST(HttpRequest.BodyPublishers.ofString("{" + CREDENCIAIS + "}")));
    }

    private HttpRequest.Builder para(String rota) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + porta + "/api/v1" + rota))
                .header("Content-Type", "application/json");
    }

    private HttpResponse<String> enviar(HttpRequest.Builder requisicao) throws Exception {
        return cliente.send(requisicao.build(), HttpResponse.BodyHandlers.ofString());
    }
}
