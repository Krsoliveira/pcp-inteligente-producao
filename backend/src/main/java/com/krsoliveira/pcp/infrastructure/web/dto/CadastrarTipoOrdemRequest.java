package com.krsoliveira.pcp.infrastructure.web.dto;

import com.krsoliveira.pcp.application.ordem.CadastrarTipoOrdem;
import com.krsoliveira.pcp.domain.ordem.TipoOrdem;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Corpo da requisição de cadastro de tipo de ordem.
 *
 * @param cor código hexadecimal de 7 caracteres (ex.: "#1565c0")
 */
public record CadastrarTipoOrdemRequest(

        @NotBlank(message = "nome é obrigatório")
        @Size(max = 60, message = "nome deve ter no máximo 60 caracteres")
        String nome,

        @Size(max = 200, message = "descrição deve ter no máximo 200 caracteres")
        String descricao,

        @NotBlank(message = "cor é obrigatória")
        @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "cor deve ser um código hex válido (ex.: #1565c0)")
        String cor,

        @Pattern(regexp = TipoOrdem.FORMATO_DA_SIGLA, message = "sigla deve ter de 2 a 4 letras, sem acento")
        @Schema(description = "Início do código das ordens do tipo. Sem ela, as ordens usam OP.", example = "PRD")
        String sigla) {

    public CadastrarTipoOrdem.Comando paraComando() {
        return new CadastrarTipoOrdem.Comando(nome, descricao, cor, sigla);
    }
}
