package com.krsoliveira.pcp.application.fornecedor;

import com.krsoliveira.pcp.application.comum.ConflitoException;
import com.krsoliveira.pcp.domain.fornecedor.Fornecedor;

/** Outro fornecedor, ativo ou não, já usa o nome ou o CNPJ. */
public class FornecedorJaCadastradoException extends ConflitoException {

    private FornecedorJaCadastradoException(String mensagem) {
        super(mensagem);
    }

    static FornecedorJaCadastradoException peloNome(Fornecedor existente) {
        return comSituacao("Já existe um fornecedor com o nome \"%s\"".formatted(existente.nome()), existente);
    }

    static FornecedorJaCadastradoException peloCnpj(Fornecedor existente) {
        return comSituacao("Já existe um fornecedor com este CNPJ", existente);
    }

    /** O inativo não aparece para escolha na nota: sem esta explicação, a recusa pareceria um engano. */
    private static FornecedorJaCadastradoException comSituacao(String motivo, Fornecedor existente) {
        return new FornecedorJaCadastradoException(
                existente.ativo()
                        ? motivo + "."
                        : motivo + ", mas ele está inativo. Para usá-lo, reative-o em Cadastros › Fornecedores.");
    }
}
