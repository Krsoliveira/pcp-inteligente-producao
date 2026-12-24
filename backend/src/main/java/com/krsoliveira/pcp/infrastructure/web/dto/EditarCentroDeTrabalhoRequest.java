package com.krsoliveira.pcp.infrastructure.web.dto;

import com.krsoliveira.pcp.application.centro.EditarCentroDeTrabalho;
import com.krsoliveira.pcp.domain.centro.CentroDeTrabalho;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/**
 * Corpo da alteração de um centro de trabalho.
 *
 * @param versao a versão que a tela leu. Se não for mais a atual, a alteração é recusada com 409 (ADR-0034).
 */
public record EditarCentroDeTrabalhoRequest(
        @NotBlank(message = "nome é obrigatório")
        @Size(max = CentroDeTrabalho.TAMANHO_MAXIMO_DO_NOME, message = "nome deve ter no máximo 60 caracteres")
        String nome,

        @Size(
                max = CentroDeTrabalho.TAMANHO_MAXIMO_DA_DESCRICAO,
                message = "descrição deve ter no máximo 200 caracteres")
        String descricao,

        @NotNull(message = "versão é obrigatória") @PositiveOrZero(message = "versão inválida")
        Long versao) {

    public EditarCentroDeTrabalho.Comando paraComando(UUID id) {
        return new EditarCentroDeTrabalho.Comando(id, nome, descricao, versao);
    }
}
