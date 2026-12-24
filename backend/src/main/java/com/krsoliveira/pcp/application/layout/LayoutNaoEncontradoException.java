package com.krsoliveira.pcp.application.layout;

import com.krsoliveira.pcp.application.comum.RecursoNaoEncontradoException;

import java.util.UUID;

/** O layout não existe ou é de outra pessoa: a resposta é a mesma, para não revelar que ele existe. */
public class LayoutNaoEncontradoException extends RecursoNaoEncontradoException {

    public LayoutNaoEncontradoException(UUID id) {
        super("Layout não encontrado: %s.".formatted(id));
    }
}
