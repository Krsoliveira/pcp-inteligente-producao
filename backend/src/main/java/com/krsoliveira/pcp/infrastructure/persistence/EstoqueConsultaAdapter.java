package com.krsoliveira.pcp.infrastructure.persistence;

import com.krsoliveira.pcp.domain.auditoria.Pagina;
import com.krsoliveira.pcp.domain.comum.PedidoDePagina;
import com.krsoliveira.pcp.domain.estoque.ConsultaEstoque;
import com.krsoliveira.pcp.domain.estoque.FiltroEstoque;
import com.krsoliveira.pcp.domain.estoque.PosicaoEstoque;
import com.krsoliveira.pcp.domain.estoque.ResumoEstoque;
import com.krsoliveira.pcp.domain.material.TipoMaterial;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

/**
 * ADAPTADOR de leitura: posição de estoque agregada no banco a partir dos lotes, uma
 * linha por material (GROUP BY) — sem carregar os lotes na memória.
 */
@Repository
public class EstoqueConsultaAdapter implements ConsultaEstoque {

    private static final String NENHUM_CODIGO = "";

    private final EstoqueSpringDataRepository estoque;

    EstoqueConsultaAdapter(EstoqueSpringDataRepository estoque) {
        this.estoque = estoque;
    }

    @Override
    public List<PosicaoEstoque> posicoes(LocalDate hoje) {
        return estoque.posicoes(hoje).stream()
                .map(EstoqueConsultaAdapter::posicao)
                .toList();
    }

    @Override
    public PosicaoEstoque posicaoDe(UUID materialId, LocalDate hoje) {
        // Lista de no máximo uma linha: sem lote, o GROUP BY não devolve nenhuma.
        return estoque.posicaoDe(materialId, hoje).stream()
                .map(EstoqueConsultaAdapter::posicao)
                .findFirst()
                .orElseGet(() -> PosicaoEstoque.vazia(materialId));
    }

    @Override
    public Pagina<PosicaoEstoque> pesquisar(FiltroEstoque filtro, PedidoDePagina pedido, LocalDate hoje) {
        TipoMaterial tipo = filtro.material().tipo();
        String busca = filtro.material().busca();
        String digitos = filtro.material().digitosDoCodigo();
        Page<Object[]> pagina = estoque.pesquisar(
                tipo == null ? EnumSet.allOf(TipoMaterial.class) : EnumSet.of(tipo),
                PesquisaJpa.contem(busca == null ? "" : busca),
                digitos == null ? NENHUM_CODIGO : "%" + digitos + "%",
                filtro.somenteComSaldo(),
                filtro.abaixoDoMinimo(),
                hoje,
                PesquisaJpa.pagina(pedido.pagina(), pedido.tamanho(), Sort.unsorted()));
        return new Pagina<>(
                pagina.getContent().stream()
                        .map(EstoqueConsultaAdapter::posicao)
                        .toList(),
                pedido.pagina(),
                pedido.tamanho(),
                pagina.getTotalElements());
    }

    @Override
    public ResumoEstoque resumo(LocalDate hoje, LocalDate limiteDeVencimento) {
        Object[] linha = estoque.resumo(hoje, limiteDeVencimento).getFirst();
        return new ResumoEstoque(inteiro(linha[0]), inteiro(linha[1]), inteiro(linha[2]), inteiro(linha[3]));
    }

    private static long inteiro(Object valor) {
        return ((Number) valor).longValue();
    }

    private static PosicaoEstoque posicao(Object[] linha) {
        return new PosicaoEstoque(
                (UUID) linha[0],
                decimal(linha[1]),
                ((Number) linha[2]).intValue(),
                decimal(linha[3]),
                (LocalDate) linha[4],
                (Instant) linha[5],
                ((Number) linha[6]).intValue());
    }

    private static BigDecimal decimal(Object valor) {
        return valor == null ? BigDecimal.ZERO : new BigDecimal(valor.toString());
    }
}
