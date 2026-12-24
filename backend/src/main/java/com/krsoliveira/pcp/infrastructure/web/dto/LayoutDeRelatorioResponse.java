package com.krsoliveira.pcp.infrastructure.web.dto;

import com.krsoliveira.pcp.domain.layout.LayoutDeRelatorio;
import com.krsoliveira.pcp.domain.layout.OrientacaoDaPagina;
import com.krsoliveira.pcp.domain.layout.RelatorioExportavel;
import java.util.List;
import java.util.UUID;

/** @param versao devolvida na alteração para recusar a edição feita sobre dados antigos (ADR-0034) */
public record LayoutDeRelatorioResponse(
        UUID id,
        RelatorioExportavel relatorio,
        String nome,
        List<String> colunas,
        OrientacaoDaPagina orientacao,
        long versao) {

    public static LayoutDeRelatorioResponse de(LayoutDeRelatorio layout) {
        return new LayoutDeRelatorioResponse(
                layout.id(), layout.relatorio(), layout.nome(), layout.colunas(), layout.orientacao(), layout.versao());
    }
}
