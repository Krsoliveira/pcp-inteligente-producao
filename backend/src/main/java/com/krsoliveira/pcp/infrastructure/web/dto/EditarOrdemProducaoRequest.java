package com.krsoliveira.pcp.infrastructure.web.dto;

import com.krsoliveira.pcp.application.ordem.EditarOrdemProducao;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Corpo da edição de uma ordem em planejamento. Código, material e tipo não mudam.
 *
 * @param versao a versão da ordem que a tela leu. Se não for mais a atual, a edição é recusada com 409 (ADR-0034).
 */
public record EditarOrdemProducaoRequest(

        @NotNull(message = "listaTecnicaId é obrigatório")
        UUID listaTecnicaId,

        @NotBlank(message = "centroDeTrabalho é obrigatório")
        @Size(max = 60, message = "centroDeTrabalho deve ter no máximo 60 caracteres")
        String centroDeTrabalho,

        @NotNull(message = "quantidade é obrigatória")
        @Positive(message = "quantidade deve ser maior que zero")
        Integer quantidade,

        @NotNull(message = "inicioPlanejado é obrigatório")
        LocalDate inicioPlanejado,

        @NotNull(message = "fimPlanejado é obrigatório")
        LocalDate fimPlanejado,

        @NotNull(message = "versao é obrigatória")
        @PositiveOrZero(message = "versao deve ser zero ou maior")
        Long versao) {

    public EditarOrdemProducao.Comando paraComando(UUID id) {
        return new EditarOrdemProducao.Comando(
                id, listaTecnicaId, centroDeTrabalho, quantidade, inicioPlanejado, fimPlanejado, versao);
    }
}
