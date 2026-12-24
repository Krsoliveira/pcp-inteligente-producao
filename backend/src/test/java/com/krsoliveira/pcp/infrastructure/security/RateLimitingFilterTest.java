package com.krsoliveira.pcp.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import io.github.bucket4j.TimeMeter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class RateLimitingFilterTest {

    /** Limites baixos para agilizar o teste. */
    private static final int LIMITE_LOGIN = 2;

    private static final int LIMITE_REGISTRAR = 1;

    private RateLimitingFilter filter;

    @BeforeEach
    void setUp() {
        filter = new RateLimitingFilter(LIMITE_LOGIN, LIMITE_REGISTRAR);
    }

    // -------------------------------------------------------------------------
    // Login
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("login: requisições dentro do limite são permitidas")
    void loginDentroDoLimitePermitido() throws Exception {
        for (int i = 0; i < LIMITE_LOGIN; i++) {
            var response = executar(RateLimitingFilter.ROTA_LOGIN, "192.168.1.1");
            assertThat(response.getStatus())
                    .as("requisição %d deve passar", i + 1)
                    .isNotEqualTo(429);
        }
    }

    @Test
    @DisplayName("login: retorna 429 ao exceder o limite por IP")
    void loginRetorna429AoExcederLimite() throws Exception {
        for (int i = 0; i < LIMITE_LOGIN; i++) {
            executar(RateLimitingFilter.ROTA_LOGIN, "10.0.0.1");
        }

        var response = executar(RateLimitingFilter.ROTA_LOGIN, "10.0.0.1");

        assertThat(response.getStatus()).isEqualTo(429);
        assertThat(response.getContentType()).contains("application/problem+json");
    }

    @Test
    @DisplayName("429 registra limite_excedido com método e rota, sem o IP")
    void limiteExcedidoVaiParaOLog() throws Exception {
        Logger log = (Logger) LoggerFactory.getLogger("pcp.seguranca");
        ListAppender<ILoggingEvent> registros = new ListAppender<>();
        registros.start();
        log.addAppender(registros);
        try {
            for (int i = 0; i <= LIMITE_LOGIN; i++) {
                executar(RateLimitingFilter.ROTA_LOGIN, "10.0.0.7");
            }

            assertThat(registros.list)
                    .extracting(ILoggingEvent::getFormattedMessage)
                    .containsExactly("limite_excedido requisicao=POST " + RateLimitingFilter.ROTA_LOGIN);
        } finally {
            log.detachAppender(registros);
        }
    }

    @Test
    @DisplayName("429 informa Retry-After em segundos e detail no corpo Problem Details")
    void respostaBloqueadaTemRetryAfterEDetail() throws Exception {
        for (int i = 0; i < LIMITE_LOGIN; i++) {
            executar(RateLimitingFilter.ROTA_LOGIN, "10.0.0.9");
        }

        var response = executar(RateLimitingFilter.ROTA_LOGIN, "10.0.0.9");

        int retryAfter = Integer.parseInt(response.getHeader("Retry-After"));
        assertThat(retryAfter).isBetween(1, 61);
        assertThat(response.getContentAsString())
                .contains("\"status\":429")
                .contains("\"detail\":\"Muitas tentativas. Aguarde " + retryAfter + " segundos");
    }

    /** Se este teste falhar porque o limite passou a ser somado, reveja a réplica única do docs/deploy.md (ADR-0014). */
    @Test
    @DisplayName("cada instância da API conta separado: por isso o deploy usa uma réplica só (#235)")
    void cadaInstanciaContaSeparado() throws Exception {
        for (int i = 0; i < LIMITE_LOGIN; i++) {
            executar(RateLimitingFilter.ROTA_LOGIN, "10.0.0.8");
        }
        assertThat(executar(RateLimitingFilter.ROTA_LOGIN, "10.0.0.8").getStatus())
                .isEqualTo(429);

        filter = new RateLimitingFilter(LIMITE_LOGIN, LIMITE_REGISTRAR); // a segunda instância

        assertThat(executar(RateLimitingFilter.ROTA_LOGIN, "10.0.0.8").getStatus())
                .isNotEqualTo(429);
    }

    @Test
    @DisplayName("login: IPs diferentes têm buckets independentes")
    void loginIpsDiferentesNaoCompartilhamBucket() throws Exception {
        for (int i = 0; i < LIMITE_LOGIN; i++) {
            executar(RateLimitingFilter.ROTA_LOGIN, "172.16.0.1");
        }

        // IP diferente ainda deve passar
        var response = executar(RateLimitingFilter.ROTA_LOGIN, "172.16.0.2");
        assertThat(response.getStatus()).isNotEqualTo(429);
    }

    // -------------------------------------------------------------------------
    // Registrar
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("registrar: retorna 429 ao exceder o limite por IP")
    void registrarRetorna429AoExcederLimite() throws Exception {
        for (int i = 0; i < LIMITE_REGISTRAR; i++) {
            executar(RateLimitingFilter.ROTA_REGISTRAR, "10.0.0.2");
        }

        var response = executar(RateLimitingFilter.ROTA_REGISTRAR, "10.0.0.2");

        assertThat(response.getStatus()).isEqualTo(429);
    }

    // -------------------------------------------------------------------------
    // Outras rotas
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("rotas fora de /auth não sofrem rate limiting")
    void rotasForaDeAuthNaoSofremRateLimiting() throws Exception {
        for (int i = 0; i < LIMITE_LOGIN + 10; i++) {
            var response = executar("/api/v1/ordens-producao", "10.0.0.3");
            assertThat(response.getStatus()).isNotEqualTo(429);
        }
    }

    @Test
    @DisplayName("X-Forwarded-For forjado não burla o limite: vale o IP da conexão")
    void forwardedForForjadoNaoBurlaLimite() throws Exception {
        for (int i = 0; i < LIMITE_LOGIN; i++) {
            executar(RateLimitingFilter.ROTA_LOGIN, "10.0.0.4", "198.51.100." + i);
        }

        var response = executar(RateLimitingFilter.ROTA_LOGIN, "10.0.0.4", "198.51.100.200");

        assertThat(response.getStatus()).isEqualTo(429);
    }

    @Test
    @DisplayName("usa sempre o remoteAddr, ignorando X-Forwarded-For")
    void usaRemoteAddrIgnorandoForwardedFor() {
        var request = new MockHttpServletRequest();
        request.setRemoteAddr("192.0.2.10");
        request.addHeader("X-Forwarded-For", "203.0.113.5, 10.0.0.1");

        assertThat(RateLimitingFilter.extrairIp(request)).isEqualTo("192.0.2.10");
    }

    // -------------------------------------------------------------------------
    // Memória
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("descarta buckets ociosos ao atingir o teto, sem liberar IPs ainda limitados")
    void descartaBucketsOciososAoAtingirTeto() throws Exception {
        var relogio = new RelogioFalso();
        filter = new RateLimitingFilter(LIMITE_LOGIN, LIMITE_REGISTRAR, 3, relogio);

        executar(RateLimitingFilter.ROTA_LOGIN, "10.1.0.1");
        executar(RateLimitingFilter.ROTA_LOGIN, "10.1.0.2");
        executar(RateLimitingFilter.ROTA_LOGIN, "10.1.0.3");
        assertThat(filter.quantidadeDeBuckets()).isEqualTo(3);

        relogio.avancarSegundos(61);
        executar(RateLimitingFilter.ROTA_LOGIN, "10.1.0.4");

        assertThat(filter.quantidadeDeBuckets()).isEqualTo(1);
    }

    @Test
    @DisplayName("ao atingir o teto, bucket ainda em uso não é descartado")
    void naoDescartaBucketEmUso() throws Exception {
        var relogio = new RelogioFalso();
        filter = new RateLimitingFilter(LIMITE_LOGIN, LIMITE_REGISTRAR, 2, relogio);

        for (int i = 0; i < LIMITE_LOGIN; i++) {
            executar(RateLimitingFilter.ROTA_LOGIN, "10.2.0.1");
        }
        executar(RateLimitingFilter.ROTA_LOGIN, "10.2.0.2");
        executar(RateLimitingFilter.ROTA_LOGIN, "10.2.0.3");

        // 10.2.0.1 esgotou o limite e continua bloqueado mesmo com o teto atingido
        assertThat(executar(RateLimitingFilter.ROTA_LOGIN, "10.2.0.1").getStatus())
                .isEqualTo(429);
    }

    private static final class RelogioFalso implements TimeMeter {
        private long nanos;

        void avancarSegundos(long segundos) {
            nanos += segundos * 1_000_000_000L;
        }

        @Override
        public long currentTimeNanos() {
            return nanos;
        }

        @Override
        public boolean isWallClockBased() {
            return false;
        }
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private MockHttpServletResponse executar(String uri, String ip) throws Exception {
        return executar(uri, ip, null);
    }

    private MockHttpServletResponse executar(String uri, String ip, String forwardedFor) throws Exception {
        var request = new MockHttpServletRequest("POST", uri);
        var response = new MockHttpServletResponse();
        request.setRemoteAddr(ip);
        if (forwardedFor != null) {
            request.addHeader("X-Forwarded-For", forwardedFor);
        }
        filter.doFilterInternal(request, response, new MockFilterChain());
        return response;
    }
}
