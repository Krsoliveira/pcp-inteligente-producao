package com.krsoliveira.pcp.application.material;

import com.krsoliveira.pcp.application.comum.Detalhes;
import com.krsoliveira.pcp.application.comum.EdicaoConcorrenteException;
import com.krsoliveira.pcp.application.comum.ExecucaoAuditada;
import com.krsoliveira.pcp.domain.auditoria.AcaoAuditoria;
import com.krsoliveira.pcp.domain.auditoria.TipoEntidade;
import com.krsoliveira.pcp.domain.material.Material;
import com.krsoliveira.pcp.domain.material.MaterialRepository;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * Caso de uso: definir, mudar ou remover o estoque mínimo de um material. A trilha guarda o de antes e o de depois. Duas
 * edições simultâneas não se sobrepõem (ADR-0034).
 */
public class DefinirEstoqueMinimo {

    private final MaterialRepository materiais;
    private final ExecucaoAuditada execucao;

    public DefinirEstoqueMinimo(MaterialRepository materiais, ExecucaoAuditada execucao) {
        this.materiais = materiais;
        this.execucao = execucao;
    }

    /**
     * @param quantidade na unidade do material; {@code null} remove o mínimo
     * @param versao     versão do material quando a tela abriu a edição
     */
    public record Comando(UUID materialId, BigDecimal quantidade, long versao) {}

    public Material executar(Comando comando) {
        return execucao.executar(ctx -> {
            Material atual = materiais
                    .buscarPorIdParaAtualizar(comando.materialId())
                    .orElseThrow(() -> new MaterialNaoEncontradoException(comando.materialId()));
            EdicaoConcorrenteException.exigirVersaoAtual(
                    comando.versao(), atual.getVersao(), "O material %s".formatted(atual.getCodigo()));

            Material novo = atual.comEstoqueMinimo(comando.quantidade(), ctx.usuario());
            if (mesmaQuantidade(atual.getEstoqueMinimo(), novo.getEstoqueMinimo())) {
                return atual;
            }
            materiais.salvar(novo);
            ctx.registrar(
                    TipoEntidade.MATERIAL,
                    novo.getId(),
                    novo.getCodigo(),
                    AcaoAuditoria.ALTERADO,
                    Detalhes.com("codigo", novo.getCodigo())
                            .mudanca("estoqueMinimo", atual.getEstoqueMinimo(), novo.getEstoqueMinimo()));
            return novo;
        });
    }

    /** O banco devolve 500.0000 para um 500 digitado: compara o valor, e não as casas decimais. */
    private static boolean mesmaQuantidade(BigDecimal a, BigDecimal b) {
        return a == null || b == null ? a == b : a.compareTo(b) == 0;
    }
}
