package com.krsoliveira.pcp.domain.layout;

import com.krsoliveira.pcp.domain.acesso.Permissao;

/** Relatórios que aceitam layout de colunas. Quem pode ver o relatório pode guardar layouts dele. */
public enum RelatorioExportavel {

    CONSUMO_DE_ORDENS(Permissao.RELATORIO_CONSUMO_VISUALIZAR),
    ESTOQUE(Permissao.ESTOQUE_VISUALIZAR);

    private final Permissao permissao;

    RelatorioExportavel(Permissao permissao) {
        this.permissao = permissao;
    }

    public Permissao permissao() {
        return permissao;
    }
}
