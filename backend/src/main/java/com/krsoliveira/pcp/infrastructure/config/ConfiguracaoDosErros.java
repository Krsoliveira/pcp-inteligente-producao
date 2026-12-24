package com.krsoliveira.pcp.infrastructure.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpRequest;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponse;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.net.URI;
import java.util.List;

/**
 * Mantém o {@code instance} (endereço da requisição) em toda resposta de erro. Até o Spring Framework 7.0 ele era
 * preenchido sozinho; no 7.1 deixou de ser. O contrato de {@code /api/v1} só cresce, então o campo continua (ADR-0047).
 */
@Configuration
public class ConfiguracaoDosErros implements WebMvcConfigurer {

    @Override
    public void addErrorResponseInterceptors(List<ErrorResponse.Interceptor> interceptadores) {
        interceptadores.add(new PreencheEnderecoDoErro());
    }

    private static final class PreencheEnderecoDoErro implements ErrorResponse.Interceptor {

        @Override
        public void handleError(ProblemDetail problema, ErrorResponse origem) {
            // O Spring chama a variante com a requisição; esta é obrigatória na interface e não tem o endereço.
        }

        @Override
        public void handleError(ProblemDetail problema, ErrorResponse origem, HttpRequest requisicao) {
            if (problema.getInstance() == null) {
                problema.setInstance(URI.create(requisicao.getURI().getRawPath()));
            }
        }
    }
}
