package com.krsoliveira.pcp.domain.ordem;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CodigoDaOrdemTest {

    @ParameterizedTest
    @CsvSource({"1, PRD-000001", "123, PRD-000123", "999999, PRD-999999", "1000000, PRD-1000000"})
    @DisplayName("CA-01: seis dígitos com zeros à esquerda, e sete depois de 999999")
    void formato(long numero, String esperado) {
        assertThat(CodigoDaOrdem.de("PRD", numero)).isEqualTo(esperado);
    }
}
