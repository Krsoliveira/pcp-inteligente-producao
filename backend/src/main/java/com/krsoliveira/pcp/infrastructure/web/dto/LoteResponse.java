package com.krsoliveira.pcp.infrastructure.web.dto;

import com.krsoliveira.pcp.domain.lote.Lote;
import com.krsoliveira.pcp.domain.lote.StatusLote;
import com.krsoliveira.pcp.domain.material.Material;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record LoteResponse(UUID id,
                           String numeroLote,
                           UUID materialId,
                           UUID ordemProducaoId,
                           String origem,
                           String fornecedor,
                           String notaFiscal,
                           BigDecimal quantidade,
                           String unidadeDeMedida,
                           LocalDate dataFabricacao,
                           LocalDate dataValidade,
                           StatusLote status,
                           Instant criadoEm,
                           LocalDate dataEmissaoNf,
                           LocalDate dataRecebimento,
                           String criadoPor,
                           Instant atualizadoEm,
                           String atualizadoPor,
                           BigDecimal saldo,
                           UUID notaFiscalId,
                           @Schema(description = "Só na pesquisa de lotes; nas demais respostas vem nulo.")
                           String materialCodigo,
                           @Schema(description = "Só na pesquisa de lotes; nas demais respostas vem nulo.")
                           String materialDescricao,
                           @Schema(description = "A validade é anterior a hoje, seja qual for o status. O lote bloqueado "
                                   + "que passa da validade continua BLOQUEADO; é este campo que avisa.")
                           boolean validadeExpirada) {

    /** @param hoje dia usado para decidir se o lote está vencido */
    public static LoteResponse de(Lote lote, LocalDate hoje) {
        return de(lote, null, hoje);
    }

    /** @param material o material do lote, para quem lista lotes de vários materiais; {@code null} não o descreve */
    public static LoteResponse de(Lote lote, Material material, LocalDate hoje) {
        return new LoteResponse(
                lote.getId(),
                lote.getNumeroLote(),
                lote.getMaterialId(),
                lote.getOrdemProducaoId(),
                lote.ehDeCompra() ? "COMPRA" : "PRODUCAO",
                lote.getFornecedor(),
                lote.getNotaFiscal(),
                lote.getQuantidade(),
                lote.getUnidadeDeMedida(),
                lote.getDataFabricacao(),
                lote.getDataValidade(),
                lote.statusEm(hoje),
                lote.getCriadoEm(),
                lote.getOrigemCompra() == null ? null : lote.getOrigemCompra().dataEmissaoNf(),
                lote.getOrigemCompra() == null ? null : lote.getOrigemCompra().dataRecebimento(),
                lote.getAssinatura().criadoPor(),
                lote.getAssinatura().alteradoEm(),
                lote.getAssinatura().alteradoPor(),
                lote.getSaldo(),
                lote.getNotaFiscalId(),
                material == null ? null : material.getCodigo(),
                material == null ? null : material.getDescricao(),
                lote.passouDaValidade(hoje));
    }
}
