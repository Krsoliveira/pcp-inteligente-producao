package com.krsoliveira.pcp.application.layout;

import com.krsoliveira.pcp.application.comum.EdicaoConcorrenteException;
import com.krsoliveira.pcp.application.comum.Transacao;
import com.krsoliveira.pcp.domain.layout.LayoutDeRelatorio;
import com.krsoliveira.pcp.domain.layout.LayoutDeRelatorioRepository;
import com.krsoliveira.pcp.domain.layout.OrientacaoDaPagina;

import java.util.List;
import java.util.UUID;

/** Caso de uso: mudar o nome, as colunas ou a orientação de um layout da pessoa logada (ADR-0034). */
public class AlterarLayout {

    private final LayoutDeRelatorioRepository layouts;
    private final DonoDosLayouts dono;
    private final Transacao transacao;

    public AlterarLayout(LayoutDeRelatorioRepository layouts, DonoDosLayouts dono, Transacao transacao) {
        this.layouts = layouts;
        this.dono = dono;
        this.transacao = transacao;
    }

    /** @param versao versão do layout quando a tela o leu */
    public record Comando(UUID id, String nome, List<String> colunas, OrientacaoDaPagina orientacao, long versao) {}

    public LayoutDeRelatorio executar(Comando comando) {
        return transacao.executar(() -> {
            LayoutDeRelatorio atual = layouts.buscar(comando.id(), dono.idParaGravar())
                    .orElseThrow(() -> new LayoutNaoEncontradoException(comando.id()));
            dono.exigirAcessoAo(atual.relatorio());
            EdicaoConcorrenteException.exigirVersaoAtual(comando.versao(), atual.versao(),
                    "O layout \"%s\"".formatted(atual.nome()));
            LayoutDeRelatorio novo = atual.alterar(comando.nome(), comando.colunas(), comando.orientacao());
            boolean nomeEmUso = layouts.listar(novo.usuarioId(), novo.relatorio()).stream()
                    .anyMatch(outro -> !outro.id().equals(novo.id()) && novo.temOMesmoNomeDe(outro));
            if (nomeEmUso) {
                throw new NomeDeLayoutJaUtilizadoException(novo.nome());
            }
            layouts.salvar(novo);
            return novo;
        });
    }
}
