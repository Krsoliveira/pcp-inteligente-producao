package com.krsoliveira.pcp.domain.fornecedor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.krsoliveira.pcp.domain.RegraDeNegocioException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class CnpjTest {

    @ParameterizedTest
    @DisplayName("CA-02: aceita o numérico e o alfanumérico, com ou sem pontuação, e guarda só os 14 caracteres")
    @CsvSource({
        "12.ABC.345/01DE-35, 12ABC34501DE35", // exemplo do manual da Receita Federal
        "' 12abc34501de35 ', 12ABC34501DE35",
        "11.222.333/0001-81, 11222333000181",
        "ZZ003XYZ000100, ZZ003XYZ000100" // os dois dígitos são zero
    })
    void aceita(String informado, String gravado) {
        assertThat(Cnpj.validar(informado)).isEqualTo(gravado);
    }

    @ParameterizedTest
    @DisplayName("em branco é o mesmo que sem CNPJ")
    @NullSource
    @ValueSource(strings = {"", "  "})
    void emBranco(String informado) {
        assertThat(Cnpj.validar(informado)).isNull();
    }

    @ParameterizedTest
    @DisplayName("CA-02: recusa dígito errado, outro tamanho (como o de um CPF), letra no dígito e caractere repetido")
    @ValueSource(
            strings = {
                "12.ABC.345/01DE-34",
                "12.ABC.345/01DE-45",
                "21.ABC.345/01DE-35",
                "11222333000",
                "112223330001811",
                "12ABC34501DE3A",
                "12_ABC34501DE35",
                "00000000000000",
                "ÁBCD12345678 90"
            })
    void recusa(String informado) {
        assertThatThrownBy(() -> Cnpj.validar(informado))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("O CNPJ informado não é válido. Confira os 14 caracteres.");
    }
}
