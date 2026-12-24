package com.krsoliveira.pcp.application.fornecedor;

import com.krsoliveira.pcp.application.comum.RecursoNaoEncontradoException;

import java.util.UUID;

public class FornecedorNaoEncontradoException extends RecursoNaoEncontradoException {

    public FornecedorNaoEncontradoException(UUID id) {
        super("Fornecedor não encontrado: %s.".formatted(id));
    }
}
