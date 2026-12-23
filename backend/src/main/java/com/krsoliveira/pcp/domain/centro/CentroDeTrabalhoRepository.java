package com.krsoliveira.pcp.domain.centro;

import com.krsoliveira.pcp.domain.auditoria.Pagina;
import com.krsoliveira.pcp.domain.comum.PedidoDePagina;

import java.util.Optional;
import java.util.UUID;

/** PORTA de persistência dos centros de trabalho. */
public interface CentroDeTrabalhoRepository {

    /**
     * Busca pelo nome exato para usar o centro em uma ordem: até o fim da transação, ninguém o altera nem desativa.
     * Outras ordens podem usá-lo ao mesmo tempo.
     */
    Optional<CentroDeTrabalho> buscarPorNomeParaUso(String nome);

    void salvar(CentroDeTrabalho centro);

    Optional<CentroDeTrabalho> buscarPorId(UUID id);

    /** Busca para alterar: quem mais quiser alterá-lo, ou usá-lo em uma ordem, espera o fim da transação. */
    Optional<CentroDeTrabalho> buscarPorIdParaAtualizar(UUID id);

    /**
     * Outro centro, ativo ou não, já tem este nome, sem diferenciar maiúsculas? Até o fim da transação, quem fizer a
     * mesma pergunta espera: dois cadastros simultâneos não passam juntos.
     *
     * @param id centro que está recebendo o nome, que não conta
     */
    boolean nomeUsadoPorOutro(String nome, UUID id);

    /** Em ordem alfabética. */
    Pagina<CentroDeTrabalho> pesquisar(FiltroCentros filtro, PedidoDePagina pedido);
}
