package com.krsoliveira.pcp.infrastructure.web.dto;

import com.krsoliveira.pcp.application.consumo.EstornarConsumoMaterial;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/** Corpo da requisição de estorno de consumo. O responsável é o usuário logado, não é informado no corpo. */
public record EstornarConsumoRequest(

        @NotBlank(message = "motivo é obrigatório")
        @Size(max = EstornarConsumoMaterial.MOTIVO_MAXIMO, message = "motivo pode ter no máximo {max} caracteres")
        String motivo) {

    public EstornarConsumoMaterial.Comando paraComando(UUID ordemProducaoId, UUID consumoMaterialId) {
        return new EstornarConsumoMaterial.Comando(ordemProducaoId, consumoMaterialId, motivo);
    }
}
