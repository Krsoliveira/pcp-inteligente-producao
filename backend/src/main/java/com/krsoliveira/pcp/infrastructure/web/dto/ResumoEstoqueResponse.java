package com.krsoliveira.pcp.infrastructure.web.dto;

import com.krsoliveira.pcp.domain.estoque.ResumoEstoque;

/** Alertas do estoque: materiais com lote vencendo, matérias-primas sem saldo e materiais abaixo do estoque mínimo. */
public record ResumoEstoqueResponse(
        long totalMateriais, long materiaisVencendo, long materiasPrimasSemSaldo, long materiaisAbaixoDoMinimo) {

    public static ResumoEstoqueResponse de(ResumoEstoque resumo) {
        return new ResumoEstoqueResponse(
                resumo.totalMateriais(),
                resumo.materiaisVencendo(),
                resumo.materiasPrimasSemSaldo(),
                resumo.materiaisAbaixoDoMinimo());
    }
}
