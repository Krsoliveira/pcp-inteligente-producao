package com.krsoliveira.pcp.domain.fornecedor;

import java.util.Optional;

/** PORTA de persistência dos fornecedores. */
public interface FornecedorRepository {

    /**
     * Busca pelo nome exato para usar o fornecedor em uma nota: até o fim da transação, ninguém o altera nem desativa.
     * Outras notas podem usá-lo ao mesmo tempo.
     */
    Optional<Fornecedor> buscarPorNomeParaUso(String nome);

    void salvar(Fornecedor fornecedor);
}
