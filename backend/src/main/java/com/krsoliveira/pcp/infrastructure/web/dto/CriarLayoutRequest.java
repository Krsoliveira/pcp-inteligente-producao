package com.krsoliveira.pcp.infrastructure.web.dto;

import com.krsoliveira.pcp.application.layout.CriarLayout;
import com.krsoliveira.pcp.domain.layout.LayoutDeRelatorio;
import com.krsoliveira.pcp.domain.layout.OrientacaoDaPagina;
import com.krsoliveira.pcp.domain.layout.RelatorioExportavel;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.hibernate.validator.constraints.UniqueElements;

/** Corpo do layout novo. O dono não vem aqui: é sempre quem está logado. */
public record CriarLayoutRequest(
        @NotNull(message = "relatório é obrigatório") RelatorioExportavel relatorio,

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

        @NotNull(message = "orientação é obrigatória") OrientacaoDaPagina orientacao) {

    public CriarLayout.Comando paraComando() {
        return new CriarLayout.Comando(relatorio, nome, colunas, orientacao);
    }
}
