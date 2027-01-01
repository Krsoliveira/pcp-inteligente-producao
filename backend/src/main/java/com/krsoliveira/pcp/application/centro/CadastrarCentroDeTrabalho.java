package com.krsoliveira.pcp.application.centro;

import com.krsoliveira.pcp.application.comum.Detalhes;
import com.krsoliveira.pcp.application.comum.ExecucaoAuditada;
import com.krsoliveira.pcp.domain.auditoria.AcaoAuditoria;
import com.krsoliveira.pcp.domain.auditoria.TipoEntidade;
import com.krsoliveira.pcp.domain.centro.CentroDeTrabalho;
import com.krsoliveira.pcp.domain.centro.CentroDeTrabalhoRepository;

/** Caso de uso: cadastrar um centro de trabalho, que nasce ativo. */
public class CadastrarCentroDeTrabalho {

    private final CentroDeTrabalhoRepository centros;
    private final ExecucaoAuditada execucao;

    public CadastrarCentroDeTrabalho(CentroDeTrabalhoRepository centros, ExecucaoAuditada execucao) {
        this.centros = centros;
        this.execucao = execucao;
    }

    public record Comando(String nome, String descricao) {}

    public CentroDeTrabalho executar(Comando comando) {
        return execucao.executar(ctx -> {
            CentroDeTrabalho centro = CentroDeTrabalho.criar(comando.nome(), comando.descricao(), ctx.usuario());
            if (centros.nomeUsadoPorOutro(centro.nome(), centro.id())) {
                throw new NomeDeCentroJaUtilizadoException(centro.nome());
            }
            centros.salvar(centro);
            ctx.registrar(
                    TipoEntidade.CENTRO_DE_TRABALHO,
                    centro.id(),
                    centro.nome(),
                    AcaoAuditoria.CRIADO,
                    Detalhes.com("nome", centro.nome()).e("descricao", centro.descricao()));
            return centro;
        });
    }
}
