package com.krsoliveira.pcp.domain.layout;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.krsoliveira.pcp.domain.RegraDeNegocioException;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class LayoutDeRelatorioTest {

    @Test
    @DisplayName(
            "nasce na versão 0, sem espaços em volta do nome; alterar mantém o dono e o relatório e soma 1 à versão")
    void criaEAltera() {
        LayoutDeRelatorio layout = criar("  Semanal ", List.of("codigo", "saldo"));
        assertThat(layout.nome()).isEqualTo("Semanal");
        assertThat(layout.versao()).isZero();

        LayoutDeRelatorio alterado = layout.alterar("Mensal", List.of("saldo"), OrientacaoDaPagina.RETRATO);

        assertThat(alterado)
                .isEqualTo(new LayoutDeRelatorio(
                        layout.id(),
                        layout.usuarioId(),
                        RelatorioExportavel.ESTOQUE,
                        "Mensal",
                        List.of("saldo"),
                        OrientacaoDaPagina.RETRATO,
                        1));
    }

    @Test
    @DisplayName("CA-08: nome vazio ou longo e colunas ausentes, demais, repetidas ou fora do formato são recusados")
    void recusas() {
        for (String nome : Arrays.asList(null, " ", "n".repeat(61))) {
            assertThatThrownBy(() -> criar(nome, List.of("codigo")))
                    .as("%s", nome)
                    .isInstanceOf(RegraDeNegocioException.class);
        }
        for (List<String> colunas : Arrays.asList(
                null,
                List.<String>of(),
                colunas(31),
                List.of("a", "a"),
                List.of("a b"),
                List.of("1a"),
                List.of("a".repeat(41)),
                Arrays.asList("a", null))) {
            assertThatThrownBy(() -> criar("Semanal", colunas))
                    .as("%s", colunas)
                    .isInstanceOf(RegraDeNegocioException.class);
        }
        assertThatThrownBy(() -> LayoutDeRelatorio.criar(
                        UUID.randomUUID(), RelatorioExportavel.ESTOQUE, "Semanal", List.of("a"), null))
                .isInstanceOf(RegraDeNegocioException.class);
        assertThat(criar("n".repeat(60), colunas(30)).colunas()).hasSize(30);
    }

    private static LayoutDeRelatorio criar(String nome, List<String> colunas) {
        return LayoutDeRelatorio.criar(
                UUID.randomUUID(), RelatorioExportavel.ESTOQUE, nome, colunas, OrientacaoDaPagina.PAISAGEM);
    }

    private static List<String> colunas(int quantas) {
        return IntStream.range(0, quantas).mapToObj(i -> "coluna" + i).toList();
    }
}
