package com.krsoliveira.pcp.domain.material;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.krsoliveira.pcp.domain.RegraDeNegocioException;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Testes unitários do domínio — JUnit puro, sem Spring, sem banco.
 */
class MaterialTest {

    private static final String USUARIO = "teste@pcp";

    private Material materialValido() {
        return Material.criar("103000001", "Motor elétrico 5CV", TipoMaterial.PRODUTO_ACABADO, "un", USUARIO);
    }

    @Nested
    @DisplayName("Criação")
    class Criacao {

        @Test
        @DisplayName("cria material válido com código de 9 dígitos na faixa do tipo")
        void criaMaterialValido() {
            Material material = materialValido();

            assertThat(material.getId()).isNotNull();
            assertThat(material.getCodigo()).isEqualTo("103000001");
            assertThat(material.getTipo()).isEqualTo(TipoMaterial.PRODUTO_ACABADO);
            assertThat(material.getCriadoEm()).isNotNull();
            assertThat(material.getAtualizadoEm()).isNotNull();
        }

        @Test
        @DisplayName("rejeita código em branco")
        void rejeitaCodigoEmBranco() {
            assertThatThrownBy(() -> Material.criar("  ", "Descrição", TipoMaterial.MATERIA_PRIMA, "kg", USUARIO))
                    .isInstanceOf(RegraDeNegocioException.class)
                    .hasMessageContaining("código");
        }

        @Test
        @DisplayName("rejeita código fora da faixa do tipo")
        void rejeitaCodigoForaDaFaixa() {
            assertThatThrownBy(
                            () -> Material.criar("103000001", "Descrição", TipoMaterial.MATERIA_PRIMA, "kg", USUARIO))
                    .isInstanceOf(RegraDeNegocioException.class)
                    .hasMessageContaining("faixa");
        }

        @Test
        @DisplayName("rejeita descrição em branco")
        void rejeitaDescricaoEmBranco() {
            assertThatThrownBy(() -> Material.criar("105000001", "", TipoMaterial.SEMIACABADO, "m", USUARIO))
                    .isInstanceOf(RegraDeNegocioException.class)
                    .hasMessageContaining("descrição");
        }

        @Test
        @DisplayName("rejeita tipo nulo")
        void rejeitaTipoNulo() {
            assertThatThrownBy(() -> Material.criar("103000001", "Descrição", null, "un", USUARIO))
                    .isInstanceOf(RegraDeNegocioException.class)
                    .hasMessageContaining("tipo");
        }

        @Test
        @DisplayName("rejeita unidade de medida em branco")
        void rejeitaUnidadeEmBranco() {
            assertThatThrownBy(
                            () -> Material.criar("103000001", "Descrição", TipoMaterial.PRODUTO_ACABADO, "  ", USUARIO))
                    .isInstanceOf(RegraDeNegocioException.class)
                    .hasMessageContaining("unidade");
        }
    }

    @Nested
    @DisplayName("Estoque mínimo")
    class EstoqueMinimo {

        private final Material material = Material.criar("110000001", "Aço", TipoMaterial.MATERIA_PRIMA, "kg", USUARIO);

        @Test
        @DisplayName("CA-01: nasce sem mínimo; definir e remover sobem a versão e assinam a alteração")
        void defineERemove() {
            assertThat(material.getEstoqueMinimo()).isNull();

            Material com = material.comEstoqueMinimo(new BigDecimal("500"), "gestor@pcp.com");
            assertThat(com.getEstoqueMinimo()).isEqualByComparingTo("500");
            assertThat(com.getVersao()).isEqualTo(1);
            assertThat(com.getAssinatura().alteradoPor()).isEqualTo("gestor@pcp.com");
            assertThat(com.getAssinatura().criadoPor()).isEqualTo(USUARIO);

            assertThat(com.comEstoqueMinimo(null, USUARIO).getEstoqueMinimo()).isNull();
        }

        @ParameterizedTest
        @CsvSource({"99.9999, true", "100, false", "100.0000, false", "100.0001, false", "0, true"})
        @DisplayName("CA-03, CA-05: abaixo é só menor que o mínimo; sem mínimo nunca está abaixo")
        void abaixoDoMinimo(BigDecimal saldo, boolean esperado) {
            assertThat(material.comEstoqueMinimo(new BigDecimal("100"), USUARIO).estaAbaixoDoMinimo(saldo))
                    .isEqualTo(esperado);
            assertThat(material.estaAbaixoDoMinimo(saldo)).isFalse();
        }

        @ParameterizedTest
        @ValueSource(strings = {"0.0001", "99999999.9999", "1.50000"})
        @DisplayName("CA-02: aceita de 0,0001 a 99.999.999,9999")
        void limitesAceitos(String quantidade) {
            assertThat(material.comEstoqueMinimo(new BigDecimal(quantidade), USUARIO)
                            .getEstoqueMinimo())
                    .isEqualByComparingTo(quantidade);
        }

        @ParameterizedTest
        @ValueSource(strings = {"0", "-1", "1.00001", "100000000"})
        @DisplayName("CA-02: recusa zero, negativo, mais de 4 casas e mais de 8 dígitos inteiros")
        void recusaInvalido(String quantidade) {
            assertThatThrownBy(() -> material.comEstoqueMinimo(new BigDecimal(quantidade), USUARIO))
                    .isInstanceOf(RegraDeNegocioException.class)
                    .hasMessageContaining("O estoque mínimo");
        }
    }

    @Nested
    @DisplayName("Tipo e regras de BOM")
    class TipoERegras {

        @Test
        @DisplayName("PRODUTO_ACABADO e SEMIACABADO podem ter lista técnica")
        void produtoAcabadoEsemiacabadoPodeTerListaTecnica() {
            assertThat(TipoMaterial.PRODUTO_ACABADO.podeTermListaTecnica()).isTrue();
            assertThat(TipoMaterial.SEMIACABADO.podeTermListaTecnica()).isTrue();
        }

        @Test
        @DisplayName("MATERIA_PRIMA não pode ter lista técnica")
        void materiaPrimaNaoPodeTerListaTecnica() {
            assertThat(TipoMaterial.MATERIA_PRIMA.podeTermListaTecnica()).isFalse();
        }
    }
}
