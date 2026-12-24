package com.krsoliveira.pcp.application.fornecedor;

import com.krsoliveira.pcp.application.comum.Detalhes;
import com.krsoliveira.pcp.application.comum.ExecucaoAuditada;
import com.krsoliveira.pcp.domain.auditoria.AcaoAuditoria;
import com.krsoliveira.pcp.domain.auditoria.TipoEntidade;
import com.krsoliveira.pcp.domain.fornecedor.Fornecedor;
import com.krsoliveira.pcp.domain.fornecedor.FornecedorRepository;
import java.util.UUID;
import java.util.function.BiFunction;

/**
 * Casos de uso: desativar e reativar um fornecedor. Não há exclusão, e as notas e os lotes dele não mudam. O fornecedor é
 * lido travado: a nota que está sendo lançada termina antes, ou espera e é recusada.
 */
public class SituacaoDoFornecedor {

    private final FornecedorRepository fornecedores;
    private final ExecucaoAuditada execucao;

    public SituacaoDoFornecedor(FornecedorRepository fornecedores, ExecucaoAuditada execucao) {
        this.fornecedores = fornecedores;
        this.execucao = execucao;
    }

    public Fornecedor desativar(UUID id) {
        return mudar(id, Fornecedor::desativar);
    }

    public Fornecedor reativar(UUID id) {
        return mudar(id, Fornecedor::reativar);
    }

    private Fornecedor mudar(UUID id, BiFunction<Fornecedor, String, Fornecedor> mudanca) {
        return execucao.executar(ctx -> {
            Fornecedor atual = fornecedores
                    .buscarPorIdParaAtualizar(id)
                    .orElseThrow(() -> new FornecedorNaoEncontradoException(id));
            Fornecedor novo = mudanca.apply(atual, ctx.usuario());
            fornecedores.salvar(novo);
            ctx.registrar(
                    TipoEntidade.FORNECEDOR,
                    novo.id(),
                    novo.nome(),
                    AcaoAuditoria.STATUS_ALTERADO,
                    Detalhes.vazio().mudanca("status", situacao(atual), situacao(novo)));
            return novo;
        });
    }

    private static String situacao(Fornecedor fornecedor) {
        return fornecedor.ativo() ? "ATIVO" : "INATIVO";
    }
}
