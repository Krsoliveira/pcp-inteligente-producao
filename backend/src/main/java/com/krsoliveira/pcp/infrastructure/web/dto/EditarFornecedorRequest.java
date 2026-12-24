package com.krsoliveira.pcp.infrastructure.web.dto;

import com.krsoliveira.pcp.application.fornecedor.EditarFornecedor;
import com.krsoliveira.pcp.domain.fornecedor.Fornecedor;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/**
 * Corpo da alteração de um fornecedor.
 *
 * @param cnpj em branco ou ausente, apaga o CNPJ gravado
 * @param versao a versão que a tela leu. Se não for mais a atual, a alteração é recusada com 409 (ADR-0034).
 */
public record EditarFornecedorRequest(

        @NotBlank(message = "nome é obrigatório")
        @Size(max = Fornecedor.TAMANHO_MAXIMO_DO_NOME, message = "nome deve ter no máximo 150 caracteres")
        String nome,

        @CnpjValido
        String cnpj,

        @NotNull(message = "versão é obrigatória")
        @PositiveOrZero(message = "versão inválida")
        Long versao) {

    public EditarFornecedor.Comando paraComando(UUID id) {
        return new EditarFornecedor.Comando(id, nome, cnpj, versao);
    }
}
