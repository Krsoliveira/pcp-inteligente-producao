package com.krsoliveira.pcp.infrastructure.persistence;

import com.krsoliveira.pcp.domain.estoque.ConsultaEstoque;
import com.krsoliveira.pcp.domain.estoque.PosicaoEstoque;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * ADAPTADOR de leitura: posição de estoque agregada no banco a partir dos lotes, uma
 * linha por material (GROUP BY) — sem carregar os lotes na memória.
 */
@Repository
public class EstoqueConsultaAdapter implements ConsultaEstoque {

    private final LoteSpringDataRepository lotes;

    public EstoqueConsultaAdapter(LoteSpringDataRepository lotes) {
        this.lotes = lotes;
    }

    @Override
    public List<PosicaoEstoque> posicoes(LocalDate hoje) {
        return lotes.posicoesDeEstoque(hoje).stream().map(EstoqueConsultaAdapter::posicao).toList();
    }

    @Override
    public PosicaoEstoque posicaoDe(UUID materialId, LocalDate hoje) {
        // Lista de no máximo uma linha: sem lote, o GROUP BY não devolve nenhuma.
        return lotes.posicaoDeEstoque(materialId, hoje).stream().map(EstoqueConsultaAdapter::posicao)
                .findFirst().orElseGet(() -> PosicaoEstoque.vazia(materialId));
    }

    private static PosicaoEstoque posicao(Object[] linha) {
        return new PosicaoEstoque((UUID) linha[0], decimal(linha[1]), ((Number) linha[2]).intValue(),
                decimal(linha[3]), (LocalDate) linha[4], (Instant) linha[5], ((Number) linha[6]).intValue());
    }

    private static BigDecimal decimal(Object valor) {
        return valor == null ? BigDecimal.ZERO : new BigDecimal(valor.toString());
    }
}
