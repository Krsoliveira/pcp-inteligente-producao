package com.krsoliveira.pcp.domain.centro;

import java.util.Optional;

/** PORTA de persistência dos centros de trabalho. */
public interface CentroDeTrabalhoRepository {

    /**
     * Busca pelo nome exato para usar o centro em uma ordem: até o fim da transação, ninguém o altera nem desativa.
     * Outras ordens podem usá-lo ao mesmo tempo.
     */
    Optional<CentroDeTrabalho> buscarPorNomeParaUso(String nome);
}
