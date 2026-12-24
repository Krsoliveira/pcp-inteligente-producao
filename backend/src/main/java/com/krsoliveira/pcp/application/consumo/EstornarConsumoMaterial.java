package com.krsoliveira.pcp.application.consumo;

import com.krsoliveira.pcp.application.comum.Detalhes;
import com.krsoliveira.pcp.application.comum.ExecucaoAuditada;
import com.krsoliveira.pcp.application.lote.LoteNaoEncontradoException;
import com.krsoliveira.pcp.domain.RegraDeNegocioException;
import com.krsoliveira.pcp.domain.auditoria.AcaoAuditoria;
import com.krsoliveira.pcp.domain.auditoria.TipoEntidade;
import com.krsoliveira.pcp.domain.consumo.ConsumoMaterial;
import com.krsoliveira.pcp.domain.consumo.ConsumoMaterialRepository;
import com.krsoliveira.pcp.domain.lote.AlocacaoLote;
import com.krsoliveira.pcp.domain.lote.AlocacaoLoteRepository;
import com.krsoliveira.pcp.domain.lote.Lote;
import com.krsoliveira.pcp.domain.lote.LoteRepository;
import com.krsoliveira.pcp.domain.lote.StatusLote;
import com.krsoliveira.pcp.domain.material.Material;
import com.krsoliveira.pcp.domain.material.MaterialRepository;
import com.krsoliveira.pcp.domain.ordem.OrdemProducao;
import com.krsoliveira.pcp.domain.ordem.OrdemProducaoRepository;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Caso de uso: estornar um consumo lançado errado (ADR-0041). Devolve a cada lote o que saiu dele e deixa a linha
 * pendente, para ser relançada; o item não planejado sai da ordem.
 *
 * <p>A ordem é bloqueada antes de ler o consumo, como no registro: dois estornos simultâneos não devolvem o saldo em
 * dobro, e o estorno não corre junto com a conclusão da ordem. Tudo é gravado na mesma transação.
 */
public class EstornarConsumoMaterial {

    public static final int MOTIVO_MAXIMO = 500;

    private final ConsumoMaterialRepository consumoRepository;
    private final OrdemProducaoRepository ordemRepository;
    private final MaterialRepository materialRepository;
    private final LoteRepository loteRepository;
    private final AlocacaoLoteRepository alocacaoRepository;
    private final ExecucaoAuditada execucao;

    public EstornarConsumoMaterial(
            ConsumoMaterialRepository consumoRepository,
            OrdemProducaoRepository ordemRepository,
            MaterialRepository materialRepository,
            LoteRepository loteRepository,
            AlocacaoLoteRepository alocacaoRepository,
            ExecucaoAuditada execucao) {
        this.consumoRepository = consumoRepository;
        this.ordemRepository = ordemRepository;
        this.materialRepository = materialRepository;
        this.loteRepository = loteRepository;
        this.alocacaoRepository = alocacaoRepository;
        this.execucao = execucao;
    }

    public record Comando(UUID ordemProducaoId, UUID consumoMaterialId, String motivo) {}

    public void executar(Comando comando) {
        String motivo = validarMotivo(comando.motivo());
        execucao.executar(ctx -> {
            // Ordem inexistente: para quem chama, é o consumo informado que não existe nela.
            OrdemProducao ordem = ordemRepository
                    .buscarPorIdParaAtualizar(comando.ordemProducaoId())
                    .orElseThrow(() -> new ConsumoMaterialNaoEncontradoException(comando.consumoMaterialId()));
            ConsumoMaterial consumo = consumoRepository
                    .buscarPorId(comando.consumoMaterialId())
                    .filter(c -> c.getOrdemProducaoId().equals(ordem.getId()))
                    .orElseThrow(() -> new ConsumoMaterialNaoEncontradoException(comando.consumoMaterialId()));
            ordem.exigirEmProducaoPara("estornar o consumo");

            BigDecimal quantidadeEstornada = consumo.getQuantidadeConsumida();
            String justificativaAnterior = consumo.getJustificativa();
            consumo.estornar(ctx.usuario());

            String codigoMaterial = materialRepository
                    .buscarPorId(consumo.getMaterialId())
                    .map(Material::getCodigo)
                    .orElse(null);
            List<String> resumoLotes = devolverAosLotes(ctx, consumo, ordem.getCodigo(), codigoMaterial, motivo);
            alocacaoRepository.excluirPorConsumo(consumo.getId());
            if (consumo.isNaoPlanejado()) {
                consumoRepository.excluir(consumo.getId());
            } else {
                consumoRepository.salvar(consumo);
            }

            ctx.registrar(
                    TipoEntidade.ORDEM_PRODUCAO,
                    ordem.getId(),
                    ordem.getCodigo(),
                    AcaoAuditoria.CONSUMO_ESTORNADO,
                    Detalhes.com("material", codigoMaterial)
                            .e("naoPlanejado", consumo.isNaoPlanejado() ? true : null)
                            .e("quantidadeEstornada", quantidadeEstornada)
                            .e("unidadeDeMedida", consumo.getUnidadeDeMedida())
                            .e("motivo", motivo)
                            .e("justificativaAnterior", justificativaAnterior)
                            .e("lotes", resumoLotes.isEmpty() ? null : String.join("; ", resumoLotes)));
            return null;
        });
    }

    private List<String> devolverAosLotes(
            ExecucaoAuditada.Contexto ctx,
            ConsumoMaterial consumo,
            String codigoOrdem,
            String codigoMaterial,
            String motivo) {
        // Sempre na mesma ordem: dois estornos que tocam os mesmos lotes não se bloqueiam mutuamente.
        List<AlocacaoLote> alocacoes = alocacaoRepository.listarPorConsumos(List.of(consumo.getId())).stream()
                .sorted(Comparator.comparing(AlocacaoLote::getLoteId))
                .toList();
        List<String> resumo = new ArrayList<>();
        for (AlocacaoLote alocacao : alocacoes) {
            Lote lote = loteRepository
                    .buscarPorIdParaAtualizar(alocacao.getLoteId())
                    .orElseThrow(() -> new LoteNaoEncontradoException(alocacao.getLoteId()));
            BigDecimal saldoAntes = lote.getSaldo();
            StatusLote statusAntes = lote.getStatus();

            lote.receberEstorno(alocacao, ctx.usuario());
            loteRepository.salvar(lote);
            resumo.add(lote.getNumeroLote() + ": "
                    + alocacao.getQuantidade().stripTrailingZeros().toPlainString());

            Detalhes detalhes = Detalhes.com("ordemProducao", codigoOrdem)
                    .e("material", codigoMaterial)
                    .e("quantidade", alocacao.getQuantidade())
                    .e("unidadeDeMedida", lote.getUnidadeDeMedida())
                    .e("motivo", motivo)
                    .mudanca("saldo", saldoAntes, lote.getSaldo());
            if (lote.getStatus() != statusAntes) {
                detalhes.mudanca("status", statusAntes, lote.getStatus());
            }
            ctx.registrar(
                    TipoEntidade.LOTE, lote.getId(), lote.getNumeroLote(), AcaoAuditoria.LOTE_ESTORNADO, detalhes);
        }
        return resumo;
    }

    private static String validarMotivo(String motivo) {
        if (motivo == null || motivo.isBlank()) {
            throw new RegraDeNegocioException("O motivo do estorno é obrigatório.");
        }
        String limpo = motivo.trim();
        if (limpo.length() > MOTIVO_MAXIMO) {
            throw new RegraDeNegocioException(
                    "O motivo do estorno pode ter no máximo %d caracteres.".formatted(MOTIVO_MAXIMO));
        }
        return limpo;
    }
}
