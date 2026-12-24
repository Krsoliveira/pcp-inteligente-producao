package com.krsoliveira.pcp.application.layout;

import com.krsoliveira.pcp.application.comum.Transacao;
import com.krsoliveira.pcp.domain.layout.LayoutDeRelatorio;
import com.krsoliveira.pcp.domain.layout.LayoutDeRelatorioRepository;

import java.util.UUID;

/** Caso de uso: excluir um layout da pessoa logada. É definitivo; nenhum outro dado depende dele. */
public class ExcluirLayout {

    private final LayoutDeRelatorioRepository layouts;
    private final DonoDosLayouts dono;
    private final Transacao transacao;

    public ExcluirLayout(LayoutDeRelatorioRepository layouts, DonoDosLayouts dono, Transacao transacao) {
        this.layouts = layouts;
        this.dono = dono;
        this.transacao = transacao;
    }

    public void executar(UUID id) {
        transacao.executar(() -> {
            LayoutDeRelatorio layout = layouts.buscar(id, dono.idParaGravar())
                    .orElseThrow(() -> new LayoutNaoEncontradoException(id));
            dono.exigirAcessoAo(layout.relatorio());
            layouts.excluir(layout);
            return layout;
        });
    }
}
