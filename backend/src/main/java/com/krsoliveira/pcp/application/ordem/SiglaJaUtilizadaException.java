package com.krsoliveira.pcp.application.ordem;

import com.krsoliveira.pcp.application.comum.ConflitoException;

public class SiglaJaUtilizadaException extends ConflitoException {

    public SiglaJaUtilizadaException(String sigla) {
        super("Já existe um tipo de ordem com a sigla '%s'.".formatted(sigla));
    }
}
