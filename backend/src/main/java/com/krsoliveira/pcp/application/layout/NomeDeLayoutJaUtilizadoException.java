package com.krsoliveira.pcp.application.layout;

import com.krsoliveira.pcp.application.comum.ConflitoException;

public class NomeDeLayoutJaUtilizadoException extends ConflitoException {

    public NomeDeLayoutJaUtilizadoException(String nome) {
        super("Você já tem um layout com o nome \"%s\" neste relatório.".formatted(nome));
    }
}
