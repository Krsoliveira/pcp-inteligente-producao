package com.krsoliveira.pcp.infrastructure.web.dto;

import com.krsoliveira.pcp.application.consumo.ConsultarLotesDoConsumo.LoteDoConsumo;
import com.krsoliveira.pcp.domain.lote.StatusLote;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Um lote de onde saiu o consumo; {@code quantidade} é o que volta a ele se o consumo for estornado. */
public record LoteDoConsumoResponse(UUID loteId,
                                    String numeroLote,
                                    BigDecimal quantidade,
                                    String unidadeDeMedida,
                                    StatusLote status) {

    public static LoteDoConsumoResponse de(LoteDoConsumo origem, LocalDate hoje) {
        return new LoteDoConsumoResponse(origem.lote().getId(), origem.lote().getNumeroLote(), origem.quantidade(),
                origem.lote().getUnidadeDeMedida(), origem.lote().statusEm(hoje));
    }
}
