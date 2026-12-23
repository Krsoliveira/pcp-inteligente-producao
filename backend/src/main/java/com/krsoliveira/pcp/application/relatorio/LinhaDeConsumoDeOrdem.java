package com.krsoliveira.pcp.application.relatorio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Consumo total de um componente numa ordem concluída (a soma dos lotes de onde saiu, já consolidada no consumo).
 *
 * @param desvio consumida − planejada; {@code null} se o consumo não tem quantidade consumida
 */
public record LinhaDeConsumoDeOrdem(UUID ordemId, String ordemCodigo, LocalDate fimPlanejado,
                                    String produtoCodigo, String produtoDescricao,
                                    String componenteCodigo, String componenteDescricao, String unidadeDeMedida,
                                    BigDecimal quantidadePlanejada, BigDecimal quantidadeConsumida, BigDecimal desvio) {

    private static final BigDecimal CEM = BigDecimal.valueOf(100);
    private static final int CASAS_DO_PERCENTUAL = 2;

    /** Desvio em % do planejado, com sinal; {@code null} sem consumo ou sem planejado (item adicionado à ordem). */
    public BigDecimal desvioPercentual() {
        if (desvio == null || quantidadePlanejada.signum() == 0) return null;
        return desvio.multiply(CEM).divide(quantidadePlanejada, CASAS_DO_PERCENTUAL, RoundingMode.HALF_UP);
    }

    /**
     * Houve desvio de ao menos {@code percentual}, para mais ou para menos? Consumo sem planejado é desvio de qualquer
     * tamanho. Compara sem dividir, para o arredondamento não decidir quem fica no limite.
     */
    public boolean desvioDeAoMenos(BigDecimal percentual) {
        if (desvio == null || desvio.signum() == 0) return false;
        return quantidadePlanejada.signum() == 0
                || desvio.abs().multiply(CEM).compareTo(percentual.multiply(quantidadePlanejada)) >= 0;
    }
}
