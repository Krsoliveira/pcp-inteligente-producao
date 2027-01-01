package com.krsoliveira.pcp.infrastructure.web.dto;

import com.krsoliveira.pcp.application.ordem.AtualizarTipoOrdem;
import com.krsoliveira.pcp.domain.ordem.TipoOrdem;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/**
 * Corpo da alteração de um tipo de ordem.
 *
 * @param versao opcional: a versão do tipo que a tela leu. Se não for mais a atual, a alteração é recusada com 409
 *               (ADR-0034).
 */
public record AtualizarTipoOrdemRequest(
        @NotBlank(message = "nome é obrigatório") @Size(max = 60, message = "nome deve ter no máximo 60 caracteres")
        String nome,

        @Size(max = 200, message = "descrição deve ter no máximo 200 caracteres")
        String descricao,

        @NotBlank(message = "cor é obrigatória")
        @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "cor deve ser um código hex válido (ex.: #1565c0)")
        String cor,

        @Pattern(regexp = TipoOrdem.FORMATO_DA_SIGLA, message = "sigla deve ter de 2 a 4 letras, sem acento")
        @Schema(
                description = "Nova sigla; ausente mantém a atual. Não muda depois que o tipo tem ordens.",
                example = "PRD")
        String sigla,

        @PositiveOrZero(message = "versão inválida") Long versao) {

    public AtualizarTipoOrdem.Comando paraComando(UUID id) {
        return new AtualizarTipoOrdem.Comando(id, nome, descricao, cor, sigla, versao);
    }
}
