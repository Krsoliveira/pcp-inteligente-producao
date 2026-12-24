package com.krsoliveira.pcp.application.fornecedor;

import com.krsoliveira.pcp.application.comum.Detalhes;
import com.krsoliveira.pcp.application.comum.EdicaoConcorrenteException;
import com.krsoliveira.pcp.application.comum.ExecucaoAuditada;
import com.krsoliveira.pcp.domain.auditoria.AcaoAuditoria;
import com.krsoliveira.pcp.domain.auditoria.TipoEntidade;
import com.krsoliveira.pcp.domain.fornecedor.Fornecedor;
import com.krsoliveira.pcp.domain.fornecedor.FornecedorRepository;
import java.util.Objects;
import java.util.UUID;

/**
 * Caso de uso: mudar o nome e o CNPJ de um fornecedor. O nome novo vale para todas as notas e lotes dele, inclusive os
 * antigos (ADR-0050); a trilha guarda o de antes. Duas edições simultâneas não se sobrepõem (ADR-0034).
 */
public class EditarFornecedor {

    private final FornecedorRepository fornecedores;
    private final ExecucaoAuditada execucao;

    public EditarFornecedor(FornecedorRepository fornecedores, ExecucaoAuditada execucao) {
        this.fornecedores = fornecedores;
        this.execucao = execucao;
    }

    /** @param versao versão do fornecedor quando a tela abriu a edição */
    public record Comando(UUID id, String nome, String cnpj, long versao) {}

    public Fornecedor executar(Comando comando) {
        return execucao.executar(ctx -> {
            Fornecedor atual = fornecedores
                    .buscarPorIdParaAtualizar(comando.id())
                    .orElseThrow(() -> new FornecedorNaoEncontradoException(comando.id()));
            EdicaoConcorrenteException.exigirVersaoAtual(
                    comando.versao(), atual.versao(), "O fornecedor \"%s\"".formatted(atual.nome()));

            Fornecedor novo = atual.alterar(comando.nome(), comando.cnpj(), ctx.usuario());
            boolean mudaNome = !novo.nome().equals(atual.nome());
            boolean mudaCnpj = !Objects.equals(novo.cnpj(), atual.cnpj());
            if (!mudaNome && !mudaCnpj) {
                return atual;
            }
            if (mudaNome) {
                fornecedores.buscarOutroComNome(novo.nome(), novo.id()).ifPresent(outro -> {
                    throw FornecedorJaCadastradoException.peloNome(outro);
                });
            }
            if (mudaCnpj && novo.cnpj() != null) {
                fornecedores.buscarOutroComCnpj(novo.cnpj(), novo.id()).ifPresent(outro -> {
                    throw FornecedorJaCadastradoException.peloCnpj(outro);
                });
            }
            fornecedores.salvar(novo);

            Detalhes detalhes = Detalhes.com("nome", novo.nome());
            if (mudaNome) {
                detalhes.mudanca("nome", atual.nome(), novo.nome());
            }
            if (mudaCnpj) {
                detalhes.mudanca("cnpj", atual.cnpj(), novo.cnpj());
            }
            ctx.registrar(TipoEntidade.FORNECEDOR, novo.id(), novo.nome(), AcaoAuditoria.ALTERADO, detalhes);
            return novo;
        });
    }
}
