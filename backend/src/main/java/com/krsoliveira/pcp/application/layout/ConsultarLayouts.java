package com.krsoliveira.pcp.application.layout;

import com.krsoliveira.pcp.domain.layout.LayoutDeRelatorio;
import com.krsoliveira.pcp.domain.layout.LayoutDeRelatorioRepository;
import com.krsoliveira.pcp.domain.layout.RelatorioExportavel;

import java.util.List;

/** Caso de uso: os layouts que a pessoa logada guardou para um relatório. */
public class ConsultarLayouts {

    private final LayoutDeRelatorioRepository layouts;
    private final DonoDosLayouts dono;

    public ConsultarLayouts(LayoutDeRelatorioRepository layouts, DonoDosLayouts dono) {
        this.layouts = layouts;
        this.dono = dono;
    }

    public List<LayoutDeRelatorio> executar(RelatorioExportavel relatorio) {
        dono.exigirAcessoAo(relatorio);
        return layouts.listar(dono.id(), relatorio);
    }
}
