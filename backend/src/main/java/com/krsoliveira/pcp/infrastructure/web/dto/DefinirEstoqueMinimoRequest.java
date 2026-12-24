package com.krsoliveira.pcp.infrastructure.web.dto;

import com.krsoliveira.pcp.application.material.DefinirEstoqueMinimo;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * Corpo da definição do estoque mínimo.
 *
 * @param quantidade na unidade do material; nula remove o mínimo
 * @param versao     a versão que a tela leu. Se não for mais a atual, a alteração é recusada com 409 (ADR-0034).
 */
public record DefinirEstoqueMinimoRequest(
        @DecimalMin(value = "0.0001", message = "O estoque mínimo deve ser maior que zero.")
        @Digits(
                integer = 8,
                fraction = 4,
                message = "O estoque mínimo aceita até 8 dígitos inteiros e 4 casas decimais.")
        BigDecimal quantidade,

        @NotNull(message = "versão é obrigatória") @PositiveOrZero(message = "versão inválida")
        Long versao) {

    public DefinirEstoqueMinimo.Comando paraComando(UUID materialId) {
        return new DefinirEstoqueMinimo.Comando(materialId, quantidade, versao);
    }
}
