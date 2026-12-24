package com.krsoliveira.pcp.domain.fornecedor;

import com.krsoliveira.pcp.domain.RegraDeNegocioException;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * CNPJ numérico ou alfanumérico, este emitido desde julho de 2026. O dígito verificador segue o manual da Receita Federal:
 * módulo 11, pesos de 2 a 9 da direita para a esquerda, e cada caractere vale o seu código ASCII menos 48.
 */
public final class Cnpj {

    private static final Pattern PONTUACAO = Pattern.compile("[\\s./-]");
    private static final Pattern FORMATO = Pattern.compile("[0-9A-Z]{12}[0-9]{2}");
    private static final int TAMANHO_SEM_DIGITOS = 12;
    private static final int MAIOR_PESO = 9;
    private static final int MENOR_PESO = 2;
    private static final int MODULO = 11;

    private Cnpj() {
    }

    /** Os 14 caracteres, sem pontuação e em maiúsculas, ou nulo se vier em branco. */
    public static String validar(String informado) {
        String cnpj = semPontuacao(informado);
        if (cnpj.isEmpty()) {
            return null;
        }
        if (!FORMATO.matcher(cnpj).matches() || repeteUmCaractere(cnpj) || !cnpj.endsWith(digitosDe(cnpj))) {
            throw new RegraDeNegocioException("O CNPJ informado não é válido. Confira os 14 caracteres.");
        }
        return cnpj;
    }

    /** Texto digitado, inteiro ou só um trecho, na forma em que o CNPJ é gravado. */
    static String semPontuacao(String texto) {
        return texto == null ? "" : PONTUACAO.matcher(texto).replaceAll("").toUpperCase(Locale.ROOT);
    }

    /** 00.000.000/0000-00 passa na conta do dígito, mas não é de ninguém. */
    private static boolean repeteUmCaractere(String cnpj) {
        return cnpj.chars().distinct().count() == 1;
    }

    private static String digitosDe(String cnpj) {
        String base = cnpj.substring(0, TAMANHO_SEM_DIGITOS);
        String primeiro = digitoDe(base);
        return primeiro + digitoDe(base + primeiro);
    }

    private static String digitoDe(String base) {
        int soma = 0;
        int peso = MENOR_PESO;
        for (int i = base.length() - 1; i >= 0; i--) {
            soma += (base.charAt(i) - '0') * peso;
            peso = peso == MAIOR_PESO ? MENOR_PESO : peso + 1;
        }
        int resto = soma % MODULO;
        return String.valueOf(resto < 2 ? 0 : MODULO - resto);
    }
}
