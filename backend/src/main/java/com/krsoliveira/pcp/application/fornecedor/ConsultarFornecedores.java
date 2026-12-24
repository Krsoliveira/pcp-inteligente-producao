package com.krsoliveira.pcp.application.fornecedor;

import com.krsoliveira.pcp.domain.auditoria.Pagina;
import com.krsoliveira.pcp.domain.comum.PedidoDePagina;
import com.krsoliveira.pcp.domain.fornecedor.FiltroFornecedores;
import com.krsoliveira.pcp.domain.fornecedor.Fornecedor;
import com.krsoliveira.pcp.domain.fornecedor.FornecedorRepository;

import java.util.UUID;

/** Caso de uso: consultar os fornecedores. */
public class ConsultarFornecedores {

    private final FornecedorRepository fornecedores;

    public ConsultarFornecedores(FornecedorRepository fornecedores) {
        this.fornecedores = fornecedores;
    }

    public Pagina<Fornecedor> pesquisar(FiltroFornecedores filtro, PedidoDePagina pedido) {
        return fornecedores.pesquisar(filtro, pedido);
    }

    public Fornecedor porId(UUID id) {
        return fornecedores.buscarPorId(id).orElseThrow(() -> new FornecedorNaoEncontradoException(id));
    }
}
