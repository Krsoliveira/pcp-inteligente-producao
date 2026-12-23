package com.krsoliveira.pcp.domain.ordem;

/** Porta do contador de códigos: uma sequência independente por sigla (ADR-0042). */
public interface SequenciaDeCodigoDaOrdem {

    /**
     * Soma um ao contador da sigla e devolve o número, começando em 1. Vale só se a transação for confirmada, e
     * segura a sigla até lá: quem pede o próximo número da mesma sigla espera.
     */
    long proximoNumero(String sigla);
}
