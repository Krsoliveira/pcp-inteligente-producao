package com.krsoliveira.pcp.domain.ordem;

/**
 * Em que sequência a pesquisa devolve as ordens.
 *
 * MAIS_RECENTES — data de criação, da mais nova para a mais antiga (padrão).
 * FIM_PLANEJADO — do fim planejado mais antigo para o mais distante: nas atrasadas, a mais atrasada vem primeiro.
 */
public enum OrdenacaoDeOrdens {
    MAIS_RECENTES,
    FIM_PLANEJADO
}
