package com.krsoliveira.pcp.application.centro;

import com.krsoliveira.pcp.application.comum.RecursoNaoEncontradoException;

import java.util.UUID;

public class CentroDeTrabalhoNaoEncontradoException extends RecursoNaoEncontradoException {

    public CentroDeTrabalhoNaoEncontradoException(UUID id) {
        super("Centro de trabalho não encontrado: %s.".formatted(id));
    }
}
