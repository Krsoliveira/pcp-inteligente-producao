package com.krsoliveira.pcp.infrastructure.web.dto;

import com.krsoliveira.pcp.application.ordem.CriarOrdemProducao;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Corpo da requisição de criação de ordem.
 *
 * As anotações de Bean Validation barram requisições malformadas ANTES de
 * chegar ao caso de uso (HTTP 400). As regras de NEGÓCIO continuam no domínio —
 * esta camada valida apenas formato/presença.
 *
 * Fase 5a (ADR-0007): produto (String) substituído por materialId + listaTecnicaId (UUIDs).
 */
public record CriarOrdemProducaoRequest(
        @Schema(
                deprecated = true,
                description = "Obsoleto: deixe vazio e o código é gerado pela sigla do tipo "
                        + "(ex.: PRD-000001). Se enviado, é respeitado.")
        @Size(max = 30, message = "codigo deve ter no máximo 30 caracteres")
        String codigo,

        @NotNull(message = "materialId é obrigatório") UUID materialId,

        @NotNull(message = "listaTecnicaId é obrigatório") UUID listaTecnicaId,

        UUID tipoOrdemId,

        @NotBlank(message = "centroDeTrabalho é obrigatório")
        @Size(max = 60, message = "centroDeTrabalho deve ter no máximo 60 caracteres")
        String centroDeTrabalho,

        @NotNull(message = "quantidade é obrigatória") @Positive(message = "quantidade deve ser maior que zero")
        Integer quantidade,

        @NotNull(message = "inicioPlanejado é obrigatório") LocalDate inicioPlanejado,

        @NotNull(message = "fimPlanejado é obrigatório") LocalDate fimPlanejado) {

    public CriarOrdemProducao.Comando paraComando() {
        return new CriarOrdemProducao.Comando(
                codigo,
                materialId,
                listaTecnicaId,
                tipoOrdemId,
                centroDeTrabalho,
                quantidade,
                inicioPlanejado,
                fimPlanejado);
    }
}
