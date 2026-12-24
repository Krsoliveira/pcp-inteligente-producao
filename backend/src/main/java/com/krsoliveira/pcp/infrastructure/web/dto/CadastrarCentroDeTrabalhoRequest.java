package com.krsoliveira.pcp.infrastructure.web.dto;

import com.krsoliveira.pcp.application.centro.CadastrarCentroDeTrabalho;
import com.krsoliveira.pcp.domain.centro.CentroDeTrabalho;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Corpo do cadastro de um centro de trabalho. */
public record CadastrarCentroDeTrabalhoRequest(
        @NotBlank(message = "nome é obrigatório")
        @Size(max = CentroDeTrabalho.TAMANHO_MAXIMO_DO_NOME, message = "nome deve ter no máximo 60 caracteres")
        String nome,

        @Size(
                max = CentroDeTrabalho.TAMANHO_MAXIMO_DA_DESCRICAO,
                message = "descrição deve ter no máximo 200 caracteres")
        String descricao) {

    public CadastrarCentroDeTrabalho.Comando paraComando() {
        return new CadastrarCentroDeTrabalho.Comando(nome, descricao);
    }
}
