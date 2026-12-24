package com.krsoliveira.pcp.application.layout;

import com.krsoliveira.pcp.application.comum.Transacao;
import com.krsoliveira.pcp.domain.RegraDeNegocioException;
import com.krsoliveira.pcp.domain.layout.LayoutDeRelatorio;
import com.krsoliveira.pcp.domain.layout.LayoutDeRelatorioRepository;
import com.krsoliveira.pcp.domain.layout.OrientacaoDaPagina;
import com.krsoliveira.pcp.domain.layout.RelatorioExportavel;
import java.util.List;

/** Caso de uso: guardar um layout. É preferência pessoal, sem efeito na produção, e por isso não vai para a trilha. */
public class CriarLayout {

    private final LayoutDeRelatorioRepository layouts;
    private final DonoDosLayouts dono;
    private final Transacao transacao;

    public CriarLayout(LayoutDeRelatorioRepository layouts, DonoDosLayouts dono, Transacao transacao) {
        this.layouts = layouts;
        this.dono = dono;
        this.transacao = transacao;
    }

    public record Comando(
            RelatorioExportavel relatorio, String nome, List<String> colunas, OrientacaoDaPagina orientacao) {}

    public LayoutDeRelatorio executar(Comando comando) {
        dono.exigirAcessoAo(comando.relatorio());
        return transacao.executar(() -> {
            LayoutDeRelatorio novo = LayoutDeRelatorio.criar(
                    dono.idParaGravar(), comando.relatorio(), comando.nome(), comando.colunas(), comando.orientacao());
            List<LayoutDeRelatorio> existentes = layouts.listar(novo.usuarioId(), novo.relatorio());
            if (existentes.stream().anyMatch(novo::temOMesmoNomeDe)) {
                throw new NomeDeLayoutJaUtilizadoException(novo.nome());
            }
            if (existentes.size() >= LayoutDeRelatorio.MAXIMO_POR_RELATORIO) {
                throw new RegraDeNegocioException(
                        "Você já tem %d layouts neste relatório, o máximo. Exclua algum para salvar outro."
                                .formatted(LayoutDeRelatorio.MAXIMO_POR_RELATORIO));
            }
            layouts.salvar(novo);
            return novo;
        });
    }
}
