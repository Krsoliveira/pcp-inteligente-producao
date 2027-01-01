package com.krsoliveira.pcp.domain.estoque;

import com.krsoliveira.pcp.domain.material.FiltroMateriais;

/**
 * Critérios de pesquisa do estoque.
 *
 * @param material       busca por código ou descrição e tipo do material
 * @param somenteComSaldo só materiais com saldo disponível
 * @param abaixoDoMinimo  só materiais com saldo disponível menor que o estoque mínimo
 */
public record FiltroEstoque(FiltroMateriais material, boolean somenteComSaldo, boolean abaixoDoMinimo) {

    public static FiltroEstoque semFiltro() {
        return new FiltroEstoque(FiltroMateriais.semFiltro(), false, false);
    }
}
