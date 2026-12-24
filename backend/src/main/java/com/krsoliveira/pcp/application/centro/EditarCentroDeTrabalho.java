package com.krsoliveira.pcp.application.centro;

import com.krsoliveira.pcp.application.comum.Detalhes;
import com.krsoliveira.pcp.application.comum.EdicaoConcorrenteException;
import com.krsoliveira.pcp.application.comum.ExecucaoAuditada;
import com.krsoliveira.pcp.domain.auditoria.AcaoAuditoria;
import com.krsoliveira.pcp.domain.auditoria.TipoEntidade;
import com.krsoliveira.pcp.domain.centro.CentroDeTrabalho;
import com.krsoliveira.pcp.domain.centro.CentroDeTrabalhoRepository;
import java.util.Objects;
import java.util.UUID;

/**
 * Caso de uso: mudar o nome e a descrição de um centro de trabalho. O nome novo vale para todas as ordens dele, inclusive
 * as antigas (ADR-0043); a trilha guarda o de antes. Duas edições simultâneas não se sobrepõem (ADR-0034).
 */
public class EditarCentroDeTrabalho {

    private final CentroDeTrabalhoRepository centros;
    private final ExecucaoAuditada execucao;

    public EditarCentroDeTrabalho(CentroDeTrabalhoRepository centros, ExecucaoAuditada execucao) {
        this.centros = centros;
        this.execucao = execucao;
    }

    /** @param versao versão do centro quando a tela abriu a edição */
    public record Comando(UUID id, String nome, String descricao, long versao) {}

    public CentroDeTrabalho executar(Comando comando) {
        return execucao.executar(ctx -> {
            CentroDeTrabalho atual = centros.buscarPorIdParaAtualizar(comando.id())
                    .orElseThrow(() -> new CentroDeTrabalhoNaoEncontradoException(comando.id()));
            EdicaoConcorrenteException.exigirVersaoAtual(
                    comando.versao(), atual.versao(), "O centro de trabalho \"%s\"".formatted(atual.nome()));

            CentroDeTrabalho novo = atual.alterar(comando.nome(), comando.descricao(), ctx.usuario());
            boolean mudaNome = !novo.nome().equals(atual.nome());
            boolean mudaDescricao = !Objects.equals(novo.descricao(), atual.descricao());
            if (!mudaNome && !mudaDescricao) {
                return atual;
            }
            if (mudaNome && centros.nomeUsadoPorOutro(novo.nome(), novo.id())) {
                throw new NomeDeCentroJaUtilizadoException(novo.nome());
            }

            centros.salvar(novo);
            Detalhes detalhes = Detalhes.com("nome", novo.nome());
            if (mudaNome) {
                detalhes.mudanca("nome", atual.nome(), novo.nome());
            }
            if (mudaDescricao) {
                detalhes.mudanca("descricao", atual.descricao(), novo.descricao());
            }
            ctx.registrar(TipoEntidade.CENTRO_DE_TRABALHO, novo.id(), novo.nome(), AcaoAuditoria.ALTERADO, detalhes);
            return novo;
        });
    }
}
