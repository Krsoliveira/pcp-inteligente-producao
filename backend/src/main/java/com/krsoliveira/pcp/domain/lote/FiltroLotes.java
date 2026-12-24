package com.krsoliveira.pcp.domain.lote;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Critérios de pesquisa de lotes. Todos são opcionais.
 *
 * @param busca      trecho do número do lote, da nota fiscal ou do fornecedor
 * @param status     somente lotes com este status no dia {@code hoje} (ver {@link Lote#statusEm})
 * @param materialId somente lotes deste material
 * @param vencendo   somente lotes que pedem atenção: disponíveis, com saldo e vencendo nos próximos
 *                   {@value #DIAS_ALERTA_DE_VENCIMENTO} dias; os já vencidos ficam de fora
 * @param indisponiveis somente os que formam o saldo indisponível do estoque: bloqueados ou vencidos, com saldo
 * @param hoje       dia usado para decidir o que está vencido ou vencendo
 */
public record FiltroLotes(String busca, StatusLote status, UUID materialId, boolean vencendo, boolean indisponiveis,
                          LocalDate hoje) {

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

    /** Último dia de validade que entra no alerta. */
    public LocalDate vencendoAte() {
        return hoje.plusDays(DIAS_ALERTA_DE_VENCIMENTO);
    }
}
