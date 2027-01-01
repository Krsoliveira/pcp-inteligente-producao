package com.krsoliveira.pcp.infrastructure.web.dto;

import com.krsoliveira.pcp.application.relatorio.LinhaDeConsumoDeOrdem;
import com.krsoliveira.pcp.application.relatorio.RelatorioConsumoDeOrdens;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Relatório de consumo de ordens concluídas: uma linha por ordem e componente. */
public record ConsumoDeOrdensResponse(LocalDate de, LocalDate ate, long totalDeOrdens, List<Linha> linhas) {

    @Schema(name = "LinhaDoRelatorioDeConsumo")
    public record Linha(
            UUID ordemId,
            String ordemCodigo,
            LocalDate fimPlanejado,
            String produtoCodigo,
            String produtoDescricao,
            String componenteCodigo,
            String componenteDescricao,
            String unidadeDeMedida,
            BigDecimal quantidadePlanejada,
            BigDecimal quantidadeConsumida,
            BigDecimal desvio,

            @Schema(description = "Desvio em % do planejado, com sinal; nulo quando o item não estava planejado.")
            BigDecimal desvioPercentual) {

        static Linha de(LinhaDeConsumoDeOrdem l) {
            return new Linha(
                    l.ordemId(),
                    l.ordemCodigo(),
                    l.fimPlanejado(),
                    l.produtoCodigo(),
                    l.produtoDescricao(),
                    l.componenteCodigo(),
                    l.componenteDescricao(),
                    l.unidadeDeMedida(),
                    l.quantidadePlanejada(),
                    l.quantidadeConsumida(),
                    l.desvio(),
                    l.desvioPercentual());
        }
    }

    public static ConsumoDeOrdensResponse de(RelatorioConsumoDeOrdens relatorio) {
        return new ConsumoDeOrdensResponse(
                relatorio.de(),
                relatorio.ate(),
                relatorio.totalDeOrdens(),
                relatorio.linhas().stream().map(Linha::de).toList());
    }
}
