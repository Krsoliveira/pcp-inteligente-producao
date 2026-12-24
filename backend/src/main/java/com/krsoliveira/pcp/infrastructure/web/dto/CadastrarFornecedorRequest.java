package com.krsoliveira.pcp.infrastructure.web.dto;

import com.krsoliveira.pcp.application.fornecedor.CadastrarFornecedor;
import com.krsoliveira.pcp.domain.fornecedor.Fornecedor;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Corpo do cadastro de um fornecedor.
 *
 * @param cnpj opcional, numérico ou alfanumérico, com ou sem pontuação
 */
public record CadastrarFornecedorRequest(

        @NotBlank(message = "nome é obrigatório")
        @Size(max = Fornecedor.TAMANHO_MAXIMO_DO_NOME, message = "nome deve ter no máximo 150 caracteres")
        String nome,

        @CnpjValido
        String cnpj) {

    public CadastrarFornecedor.Comando paraComando() {
        return new CadastrarFornecedor.Comando(nome, cnpj);
    }
}
