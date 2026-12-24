package com.krsoliveira.pcp.domain.fornecedor;

import com.krsoliveira.pcp.domain.auditoria.Pagina;
import com.krsoliveira.pcp.domain.comum.PedidoDePagina;

import java.util.Optional;
import java.util.UUID;

/** PORTA de persistência dos fornecedores. */
public interface FornecedorRepository {

    /**
     * Busca pelo nome exato para usar o fornecedor em uma nota: até o fim da transação, ninguém o altera nem desativa.
     * Outras notas podem usá-lo ao mesmo tempo.
     */
    Optional<Fornecedor> buscarPorNomeParaUso(String nome);

    void salvar(Fornecedor fornecedor);

    Optional<Fornecedor> buscarPorId(UUID id);

    /** Busca para alterar: quem mais quiser alterá-lo, ou usá-lo em uma nota, espera o fim da transação. */
    Optional<Fornecedor> buscarPorIdParaAtualizar(UUID id);

    /**
     * Outro fornecedor, ativo ou não, que já tem este nome, sem diferenciar maiúsculas. Até o fim da transação, quem
     * fizer esta busca ou a do CNPJ espera: dois cadastros simultâneos não passam juntos.
     *
     * @param id fornecedor que está recebendo o nome, que não conta
     */
    Optional<Fornecedor> buscarOutroComNome(String nome, UUID id);

    /** O mesmo, para o CNPJ. */
    Optional<Fornecedor> buscarOutroComCnpj(String cnpj, UUID id);

    /** Em ordem alfabética. */
    Pagina<Fornecedor> pesquisar(FiltroFornecedores filtro, PedidoDePagina pedido);
}
