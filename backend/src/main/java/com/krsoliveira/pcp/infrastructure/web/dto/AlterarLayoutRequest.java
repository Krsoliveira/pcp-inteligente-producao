package com.krsoliveira.pcp.infrastructure.web.dto;

import com.krsoliveira.pcp.application.layout.AlterarLayout;
import com.krsoliveira.pcp.domain.layout.LayoutDeRelatorio;
import com.krsoliveira.pcp.domain.layout.OrientacaoDaPagina;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.hibernate.validator.constraints.UniqueElements;

/**
 * Corpo da alteração de um layout; o relatório dele não muda.
 *
 * @param versao a versão que a tela leu. Se não for mais a atual, a alteração é recusada com 409 (ADR-0034).
 */
public record AlterarLayoutRequest(
        @NotBlank(message = "nome é obrigatório")
        @Size(max = LayoutDeRelatorio.TAMANHO_MAXIMO_DO_NOME, message = "nome deve ter no máximo 60 caracteres")
        String nome,

        @NotEmpty(message = "escolha ao menos uma coluna")
        @Size(max = LayoutDeRelatorio.MAXIMO_DE_COLUNAS, message = "use no máximo 30 colunas")
        @UniqueElements(message = "não repita colunas")
        List<
                        @NotNull(message = "coluna inválida")
                        @Pattern(regexp = LayoutDeRelatorio.FORMATO_DA_COLUNA, message = "coluna inválida") String>
                colunas,

        @NotNull(message = "orientação é obrigatória") OrientacaoDaPagina orientacao,

        @NotNull(message = "versão é obrigatória") @PositiveOrZero(message = "versão inválida")
        Long versao) {

    public AlterarLayout.Comando paraComando(UUID id) {
        return new AlterarLayout.Comando(id, nome, colunas, orientacao, versao);
    }
}
