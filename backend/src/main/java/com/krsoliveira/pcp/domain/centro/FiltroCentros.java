package com.krsoliveira.pcp.domain.centro;

/**
 * Critérios de pesquisa de centros de trabalho. Ambos são opcionais.
 *
 * @param busca trecho do nome, sem diferenciar maiúsculas
 * @param ativo somente os ativos ou somente os desativados
 */
public record FiltroCentros(String busca, Boolean ativo) {

    public FiltroCentros {
        busca = busca == null || busca.isBlank() ? null : busca.trim();
    }
}
