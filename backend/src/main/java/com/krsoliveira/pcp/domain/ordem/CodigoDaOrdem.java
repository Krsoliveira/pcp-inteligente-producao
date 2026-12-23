package com.krsoliveira.pcp.domain.ordem;

/** Código gerado para a ordem: a sigla do tipo e um número sequencial, como {@code PRD-000001} (ADR-0042). */
public final class CodigoDaOrdem {

    /** Seis dígitos com zeros à esquerda; acima de 999999 o número cresce. */
    private static final String FORMATO = "%s-%06d";

    private CodigoDaOrdem() {}

    /** @param tipo tipo da ordem, ou {@code null} se ela não tem tipo */
    public static String siglaPara(TipoOrdem tipo) {
        return tipo == null || tipo.getSigla() == null ? TipoOrdem.SIGLA_RESERVADA : tipo.getSigla();
    }

    public static String de(String sigla, long numero) {
        return FORMATO.formatted(sigla, numero);
    }
}
