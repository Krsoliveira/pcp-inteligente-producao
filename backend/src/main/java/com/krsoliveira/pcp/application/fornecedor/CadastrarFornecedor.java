package com.krsoliveira.pcp.application.fornecedor;

import com.krsoliveira.pcp.application.comum.Detalhes;
import com.krsoliveira.pcp.application.comum.ExecucaoAuditada;
import com.krsoliveira.pcp.domain.auditoria.AcaoAuditoria;
import com.krsoliveira.pcp.domain.auditoria.TipoEntidade;
import com.krsoliveira.pcp.domain.fornecedor.Fornecedor;
import com.krsoliveira.pcp.domain.fornecedor.FornecedorRepository;

/** Caso de uso: cadastrar um fornecedor, que nasce ativo. */
public class CadastrarFornecedor {

    private final FornecedorRepository fornecedores;
    private final ExecucaoAuditada execucao;

    public CadastrarFornecedor(FornecedorRepository fornecedores, ExecucaoAuditada execucao) {
        this.fornecedores = fornecedores;
        this.execucao = execucao;
    }

    /** @param cnpj opcional, com ou sem pontuação */
    public record Comando(String nome, String cnpj) {}

    public Fornecedor executar(Comando comando) {
        return execucao.executar(ctx -> {
            Fornecedor fornecedor = Fornecedor.criar(comando.nome(), comando.cnpj(), ctx.usuario());
            fornecedores.buscarOutroComNome(fornecedor.nome(), fornecedor.id()).ifPresent(outro -> {
                throw FornecedorJaCadastradoException.peloNome(outro);
            });
            if (fornecedor.cnpj() != null) {
                fornecedores
                        .buscarOutroComCnpj(fornecedor.cnpj(), fornecedor.id())
                        .ifPresent(outro -> {
                            throw FornecedorJaCadastradoException.peloCnpj(outro);
                        });
            }
            fornecedores.salvar(fornecedor);
            ctx.registrar(
                    TipoEntidade.FORNECEDOR,
                    fornecedor.id(),
                    fornecedor.nome(),
                    AcaoAuditoria.CRIADO,
                    Detalhes.com("nome", fornecedor.nome()).e("cnpj", fornecedor.cnpj()));
            return fornecedor;
        });
    }
}
