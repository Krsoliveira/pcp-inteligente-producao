package com.krsoliveira.pcp.domain.lote;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Critérios de pesquisa de lotes. Todos são opcionais.
 *
 * @param busca      trecho do número do lote
 * @param status     somente lotes neste status
 * @param materialId somente lotes deste material
 * @param vencendoEm quando informado, somente lotes que pedem atenção neste dia: disponíveis, com saldo e vencendo
 *                   nos próximos {@value #DIAS_ALERTA_DE_VENCIMENTO} dias; os já vencidos ficam de fora
 */
public record FiltroLotes(String busca, StatusLote status, UUID materialId, LocalDate vencendoEm) {

    /** Prazo do alerta de vencimento, o mesmo no estoque e no painel de atenção. */
    public static final int DIAS_ALERTA_DE_VENCIMENTO = 30;

    static final int TAMANHO_MAXIMO_DA_BUSCA = 100;

    public FiltroLotes {
        if (busca == null || busca.isBlank()) {
            busca = null;
        } else {
            busca = busca.trim();
            if (busca.length() > TAMANHO_MAXIMO_DA_BUSCA) {
                busca = busca.substring(0, TAMANHO_MAXIMO_DA_BUSCA);
            }
        }
    }

    /** Último dia de validade que entra no alerta; {@code null} quando não se filtra por vencimento. */
    public LocalDate vencendoAte() {
        return vencendoEm == null ? null : vencendoEm.plusDays(DIAS_ALERTA_DE_VENCIMENTO);
    }
}
