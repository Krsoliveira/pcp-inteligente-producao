package com.krsoliveira.pcp.domain.fornecedor;

/**
 * Critérios de pesquisa de fornecedores. Ambos são opcionais.
 *
 * @param busca trecho do nome, sem diferenciar maiúsculas, ou do CNPJ, com ou sem pontuação
 * @param ativo somente os ativos ou somente os desativados
 */
public record FiltroFornecedores(String busca, Boolean ativo) {

    public FiltroFornecedores {
        busca = busca == null || busca.isBlank() ? null : busca.trim();
    }

    /** A busca na forma em que o CNPJ é gravado; vazia se ela só tiver pontuação. */
    public String buscaNoCnpj() {
        return Cnpj.semPontuacao(busca);
    }
}
