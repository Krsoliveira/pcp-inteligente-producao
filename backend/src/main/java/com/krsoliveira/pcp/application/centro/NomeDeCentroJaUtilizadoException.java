package com.krsoliveira.pcp.application.centro;

import com.krsoliveira.pcp.application.comum.ConflitoException;

public class NomeDeCentroJaUtilizadoException extends ConflitoException {

    public NomeDeCentroJaUtilizadoException(String nome) {
        super("Já existe um centro de trabalho com o nome \"%s\".".formatted(nome));
    }
}
