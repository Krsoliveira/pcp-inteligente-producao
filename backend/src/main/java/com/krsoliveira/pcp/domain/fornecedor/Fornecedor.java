package com.krsoliveira.pcp.domain.fornecedor;

import com.krsoliveira.pcp.domain.auditoria.Assinatura;

import java.util.UUID;

/**
 * Empresa de quem se compra material. A nota fiscal e o lote guardam o nome dela (ADR-0050).
 *
 * @param versao soma 1 a cada alteração: quem editou sobre uma versão antiga é recusado (ADR-0034)
 */
public record Fornecedor(UUID id, String nome, boolean ativo, Assinatura assinatura, long versao) {
}
