package com.krsoliveira.pcp.application.fornecedor;

import com.krsoliveira.pcp.application.comum.ConflitoException;

/** Outro fornecedor, ativo ou não, já usa o nome ou o CNPJ. */
public class FornecedorJaCadastradoException extends ConflitoException {

    private FornecedorJaCadastradoException(String mensagem) {
        super(mensagem);
    }

    static FornecedorJaCadastradoException peloNome(String nome) {
        return new FornecedorJaCadastradoException("Já existe um fornecedor com o nome \"%s\".".formatted(nome));
    }

    static FornecedorJaCadastradoException peloCnpj() {
        return new FornecedorJaCadastradoException("Já existe um fornecedor com este CNPJ.");
    }
}
