package com.krsoliveira.pcp.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.management.ThreadMXBean;
import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import java.lang.management.ManagementFactory;
import java.security.KeyPair;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * CVE-2026-142242: o JJWT descompacta sem limite o token criptografado (JWE), e um token pequeno pode esgotar a memória.
 * Só aceitamos token assinado, então ele tem de ser recusado antes de ser descompactado. A prova é a memória alocada: o
 * conteúdo aberto tem {@value #TAMANHO_ABERTO} bytes, e a recusa não chega perto disso.
 */
class TokenCompactadoTest {

    private static final int TAMANHO_ABERTO = 64 * 1024 * 1024;
    private static final long LIMITE_DA_RECUSA = TAMANHO_ABERTO / 8;
    private static final ThreadMXBean MEMORIA = (ThreadMXBean) ManagementFactory.getThreadMXBean();
    private static final KeyPair PAR_RSA = Jwts.SIG.RS256.keyPair().build();

    private final JwtService jwtService = new JwtService("segredo-somente-de-teste-com-mais-de-32-bytes", 60_000);

    static Stream<String> tokensDeQuemNaoTemAChave() {
        return Stream.of(
                compactado()
                        .encryptWith(PAR_RSA.getPublic(), Jwts.KEY.RSA_OAEP_256, Jwts.ENC.A256GCM)
                        .compact(),
                compactado()
                        .encryptWith(Jwts.KEY.A256KW.key().build(), Jwts.KEY.A256KW, Jwts.ENC.A256GCM)
                        .compact(),
                compactado()
                        .encryptWith(Jwts.ENC.A256GCM.key().build(), Jwts.ENC.A256GCM)
                        .compact(),
                compactado().signWith(Jwts.SIG.HS256.key().build()).compact(),
                compactado().compact());
    }

    @ParameterizedTest(name = "caso {index}")
    @MethodSource("tokensDeQuemNaoTemAChave")
    @DisplayName("token compactado (criptografado, com assinatura falsa ou sem assinatura) é recusado sem ser aberto")
    void recusadoSemDescompactar(String token) {
        jwtService.gerarToken("aquecimento@teste.local", null);

        long alocada = memoriaAlocadaPor(
                () -> assertThatThrownBy(() -> jwtService.extrairEmail(token)).isInstanceOf(JwtException.class));

        assertThat(alocada).isLessThan(LIMITE_DA_RECUSA);
    }

    @Test
    @DisplayName("controle: quem configura a chave de decifrar abre o conteúdo inteiro, e a medição enxerga isso")
    void medicaoEnxergaADescompactacao() {
        String token = compactado()
                .encryptWith(PAR_RSA.getPublic(), Jwts.KEY.RSA_OAEP_256, Jwts.ENC.A256GCM)
                .compact();

        long alocada = memoriaAlocadaPor(
                () -> Jwts.parser().decryptWith(PAR_RSA.getPrivate()).build().parseEncryptedContent(token));

        assertThat(alocada).isGreaterThan(TAMANHO_ABERTO);
    }

    private static JwtBuilder compactado() {
        return Jwts.builder().content(new byte[TAMANHO_ABERTO]).compressWith(Jwts.ZIP.DEF);
    }

    private static long memoriaAlocadaPor(Runnable acao) {
        long antes = MEMORIA.getCurrentThreadAllocatedBytes();
        acao.run();
        return MEMORIA.getCurrentThreadAllocatedBytes() - antes;
    }
}
