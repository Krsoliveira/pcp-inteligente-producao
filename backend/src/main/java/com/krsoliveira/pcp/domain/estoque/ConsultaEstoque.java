package com.krsoliveira.pcp.domain.estoque;

import com.krsoliveira.pcp.domain.auditoria.Pagina;
import com.krsoliveira.pcp.domain.comum.PedidoDePagina;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Porta de leitura: posição de estoque por material, agregada a partir dos lotes. */
public interface ConsultaEstoque {

    /** Uma posição por material que tem ao menos um lote; {@code hoje} define o que está vencido. */
    List<PosicaoEstoque> posicoes(LocalDate hoje);

    /** A posição só deste material; {@link PosicaoEstoque#vazia} se ele nunca teve lote. */
    PosicaoEstoque posicaoDe(UUID materialId, LocalDate hoje);

    /**
     * Uma página das posições que atendem ao filtro, dos materiais com entrada mais recente para os mais antigos; quem
     * nunca teve entrada vem por último, por código.
     */
    Pagina<PosicaoEstoque> pesquisar(FiltroEstoque filtro, PedidoDePagina pedido, LocalDate hoje);

    /**
     * Os alertas sobre todos os materiais.
     *
     * @param limiteDeVencimento último dia de validade que ainda conta como "vencendo", inclusive
     */
    ResumoEstoque resumo(LocalDate hoje, LocalDate limiteDeVencimento);
}
