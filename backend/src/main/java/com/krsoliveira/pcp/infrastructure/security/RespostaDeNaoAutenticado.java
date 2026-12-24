package com.krsoliveira.pcp.infrastructure.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;

import java.io.IOException;

/**
 * Resposta 401 de rota protegida. Em geral vai sem corpo. A exceção é a sessão substituída por outro login (ADR-0046):
 * leva o código que faz a tela explicar o motivo. Quem marca a requisição é o {@link JwtAuthenticationFilter}, e só
 * quando o token seria aceito se a sessão fosse a atual.
 */
public class RespostaDeNaoAutenticado implements AuthenticationEntryPoint {

    public static final String CODIGO_SESSAO_SUBSTITUIDA = "SESSAO_SUBSTITUIDA";

    private static final String USUARIO_DA_SESSAO_SUBSTITUIDA =
            RespostaDeNaoAutenticado.class.getName() + ".usuarioDaSessaoSubstituida";

    private static final String CORPO = "{\"type\":\"about:blank\",\"title\":\"Sessão encerrada\",\"status\":401,"
            + "\"detail\":\"Sua conta foi acessada em outro lugar, e esta sessão foi encerrada.\","
            + "\"codigo\":\"" + CODIGO_SESSAO_SUBSTITUIDA + "\"}";

    static void marcarSessaoSubstituida(HttpServletRequest requisicao, String email) {
        requisicao.setAttribute(USUARIO_DA_SESSAO_SUBSTITUIDA, email);
    }

    @Override
    public void commence(HttpServletRequest requisicao, HttpServletResponse resposta, AuthenticationException erro)
            throws IOException {
        resposta.setStatus(HttpStatus.UNAUTHORIZED.value());
        if (requisicao.getAttribute(USUARIO_DA_SESSAO_SUBSTITUIDA) instanceof String email) {
            EventosDeSeguranca.sessaoSubstituida(email, requisicao.getMethod(), requisicao.getRequestURI());
            resposta.setContentType("application/problem+json;charset=UTF-8");
            resposta.getWriter().write(CORPO);
        }
    }
}
