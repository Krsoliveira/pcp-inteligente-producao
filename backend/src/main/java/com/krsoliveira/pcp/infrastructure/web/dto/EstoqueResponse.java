package com.krsoliveira.pcp.infrastructure.web.dto;

import com.krsoliveira.pcp.application.estoque.ConsultarEstoque;
import com.krsoliveira.pcp.domain.material.TipoMaterial;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Posição de estoque de um material, calculada a partir dos lotes.
 *
 * @param estoqueMinimo    nulo quando o material não tem mínimo
 * @param abaixoDoMinimo   saldo disponível menor que o mínimo; bloqueado e vencido não contam como saldo
 * @param versaoDoMaterial a versão que a tela devolve ao mudar o mínimo (ADR-0034)
 * @param totalDeLotes     todos os lotes do material, de qualquer status
 */
public record EstoqueResponse(UUID materialId,
                              String codigo,
                              String descricao,
                              TipoMaterial tipo,
                              String unidadeDeMedida,
                              BigDecimal saldoDisponivel,
                              int lotesDisponiveis,
                              BigDecimal saldoIndisponivel,
                              LocalDate proximoVencimento,
                              Instant ultimaEntrada,
                              BigDecimal estoqueMinimo,
                              boolean abaixoDoMinimo,
                              long versaoDoMaterial,
                              int totalDeLotes) {

    public static EstoqueResponse de(ConsultarEstoque.ItemEstoque item) {
        var m = item.material();
        var p = item.posicao();
        return new EstoqueResponse(m.getId(), m.getCodigo(), m.getDescricao(), m.getTipo(),
                m.getUnidadeDeMedida(), p.saldoDisponivel(), p.lotesDisponiveis(), p.saldoIndisponivel(),
                p.proximoVencimento(), p.ultimaEntrada(), m.getEstoqueMinimo(), item.abaixoDoMinimo(), m.getVersao(),
                p.totalDeLotes());
    }
}
