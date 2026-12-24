package com.krsoliveira.pcp.infrastructure.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.temporal.ChronoUnit;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Objects;
import java.util.UUID;

/**
 * Gera e valida tokens JWT com assinatura HMAC-SHA256 (HS256).
 * O segredo e a expiração vêm de variáveis de ambiente ({@code app.jwt.*}).
 */
@Service
public class JwtService {

    /** Nome registrado para o identificador de sessão (OpenID Connect). */
    private static final String SESSAO = "sid";

    private final SecretKey chave;
    private final long expiracaoMs;

    public JwtService(
            @Value("${app.jwt.secret}") String secret,
            @Value("${app.jwt.expiracao-ms}") long expiracaoMs) {
        this.chave = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expiracaoMs = expiracaoMs;
    }

    /** Gera um token JWT assinado com o e-mail como subject e a sessão aberta neste login (ADR-0046). */
    public String gerarToken(String email, UUID sessao) {
        return Jwts.builder()
                .subject(email)
                .claim(SESSAO, Objects.toString(sessao, null))
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + expiracaoMs))
                .signWith(chave)
                .compact();
    }

    /** Extrai o e-mail (subject) do token. Lança exceção se inválido. */
    public String extrairEmail(String token) {
        return claims(token).getSubject();
    }

    /** Verifica assinatura, e-mail, expiração e se o token não é anterior à última mudança de senha. */
    public boolean isValido(String token, UserDetails userDetails) {
        String email = extrairEmail(token);
        return email.equals(userDetails.getUsername()) && userDetails.isEnabled() && !isExpirado(token)
                && !anteriorAMudancaDeSenha(token, userDetails);
    }

    /**
     * O token é da sessão atual da conta? Os dois sem sessão também contam: é o token emitido antes de existir sessão
     * única, de quem ainda não entrou de novo.
     */
    boolean isDaSessaoAtual(String token, UserDetails userDetails) {
        UUID atual = userDetails instanceof UsuarioAutenticado usuario ? usuario.getSessaoAtual() : null;
        return Objects.equals(claims(token).get(SESSAO, String.class), Objects.toString(atual, null));
    }

    /**
     * A emissão do token é guardada em segundos, por isso a comparação também é: quem entra logo depois de trocar a senha,
     * no mesmo segundo, não pode ficar de fora. O que sobra é um token emitido nesse mesmo segundo, antes da troca.
     */
    private boolean anteriorAMudancaDeSenha(String token, UserDetails userDetails) {
        if (!(userDetails instanceof UsuarioAutenticado usuario) || usuario.getSenhaAlteradaEm() == null) {
            return false;
        }
        return claims(token).getIssuedAt().toInstant().isBefore(usuario.getSenhaAlteradaEm().truncatedTo(ChronoUnit.SECONDS));
    }

    private boolean isExpirado(String token) {
        return claims(token).getExpiration().before(new Date());
    }

    private Claims claims(String token) {
        return Jwts.parser()
                .verifyWith(chave)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
