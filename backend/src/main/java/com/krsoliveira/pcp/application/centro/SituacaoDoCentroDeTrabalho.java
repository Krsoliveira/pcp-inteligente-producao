package com.krsoliveira.pcp.application.centro;

import com.krsoliveira.pcp.application.comum.Detalhes;
import com.krsoliveira.pcp.application.comum.ExecucaoAuditada;
import com.krsoliveira.pcp.domain.auditoria.AcaoAuditoria;
import com.krsoliveira.pcp.domain.auditoria.TipoEntidade;
import com.krsoliveira.pcp.domain.centro.CentroDeTrabalho;
import com.krsoliveira.pcp.domain.centro.CentroDeTrabalhoRepository;
import java.util.UUID;
import java.util.function.BiFunction;

/**
 * Casos de uso: desativar e reativar um centro de trabalho. Não há exclusão, e as ordens do centro não mudam. O centro é
 * lido travado: a ordem que está sendo criada nele termina antes, ou espera e é recusada.
 */
public class SituacaoDoCentroDeTrabalho {

    private final CentroDeTrabalhoRepository centros;
    private final ExecucaoAuditada execucao;

    public SituacaoDoCentroDeTrabalho(CentroDeTrabalhoRepository centros, ExecucaoAuditada execucao) {
        this.centros = centros;
        this.execucao = execucao;
    }

    public CentroDeTrabalho desativar(UUID id) {
        return mudar(id, CentroDeTrabalho::desativar);
    }

    public CentroDeTrabalho reativar(UUID id) {
        return mudar(id, CentroDeTrabalho::reativar);
    }

    private CentroDeTrabalho mudar(UUID id, BiFunction<CentroDeTrabalho, String, CentroDeTrabalho> mudanca) {
        return execucao.executar(ctx -> {
            CentroDeTrabalho atual = centros.buscarPorIdParaAtualizar(id)
                    .orElseThrow(() -> new CentroDeTrabalhoNaoEncontradoException(id));
            CentroDeTrabalho novo = mudanca.apply(atual, ctx.usuario());
            centros.salvar(novo);
            ctx.registrar(
                    TipoEntidade.CENTRO_DE_TRABALHO,
                    novo.id(),
                    novo.nome(),
                    AcaoAuditoria.STATUS_ALTERADO,
                    Detalhes.vazio().mudanca("status", situacao(atual), situacao(novo)));
            return novo;
        });
    }

    private static String situacao(CentroDeTrabalho centro) {
        return centro.ativo() ? "ATIVO" : "INATIVO";
    }
}
