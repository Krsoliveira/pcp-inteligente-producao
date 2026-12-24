package com.krsoliveira.pcp.application.consumo;

import com.krsoliveira.pcp.domain.consumo.ConsumoMaterial;
import com.krsoliveira.pcp.domain.consumo.ConsumoMaterialRepository;
import com.krsoliveira.pcp.domain.lote.AlocacaoLote;
import com.krsoliveira.pcp.domain.lote.AlocacaoLoteRepository;
import com.krsoliveira.pcp.domain.lote.Lote;
import com.krsoliveira.pcp.domain.lote.LoteRepository;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Caso de uso: de quais lotes saiu um consumo e quanto de cada um, para confirmar o estorno (ADR-0041).
 * A linha pendente não tem lotes.
 */
public class ConsultarLotesDoConsumo {

    private final ConsumoMaterialRepository consumoRepository;
    private final AlocacaoLoteRepository alocacaoRepository;
    private final LoteRepository loteRepository;

    public ConsultarLotesDoConsumo(
            ConsumoMaterialRepository consumoRepository,
            AlocacaoLoteRepository alocacaoRepository,
            LoteRepository loteRepository) {
        this.consumoRepository = consumoRepository;
        this.alocacaoRepository = alocacaoRepository;
        this.loteRepository = loteRepository;
    }

    /** Um lote e a quantidade que o consumo tirou dele. */
    public record LoteDoConsumo(Lote lote, BigDecimal quantidade) {}

    public List<LoteDoConsumo> executar(UUID ordemProducaoId, UUID consumoMaterialId) {
        ConsumoMaterial consumo = consumoRepository
                .buscarPorId(consumoMaterialId)
                .filter(c -> c.getOrdemProducaoId().equals(ordemProducaoId))
                .orElseThrow(() -> new ConsumoMaterialNaoEncontradoException(consumoMaterialId));
        List<AlocacaoLote> alocacoes = alocacaoRepository.listarPorConsumos(List.of(consumo.getId()));
        Map<UUID, Lote> lotes =
                loteRepository
                        .buscarPorIds(
                                alocacoes.stream().map(AlocacaoLote::getLoteId).toList())
                        .stream()
                        .collect(Collectors.toMap(Lote::getId, Function.identity()));
        return alocacoes.stream()
                .map(a -> new LoteDoConsumo(lotes.get(a.getLoteId()), a.getQuantidade()))
                .sorted(Comparator.comparing(l -> l.lote().getNumeroLote()))
                .toList();
    }
}
