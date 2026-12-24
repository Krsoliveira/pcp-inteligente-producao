package com.krsoliveira.pcp.infrastructure.web.dto;

import com.krsoliveira.pcp.domain.fornecedor.Fornecedor;
import java.time.Instant;
import java.util.UUID;

/**
 * @param cnpj os 14 caracteres, sem pontuação, ou nulo
 * @param versao devolvida na alteração para recusar a edição feita sobre dados antigos (ADR-0034)
 */
public record FornecedorResponse(
        UUID id,
        String nome,
        String cnpj,
        boolean ativo,
        Instant criadoEm,
        Instant atualizadoEm,
        String criadoPor,
        String atualizadoPor,
        long versao) {

    public static FornecedorResponse de(Fornecedor fornecedor) {
        return new FornecedorResponse(
                fornecedor.id(),
                fornecedor.nome(),
                fornecedor.cnpj(),
                fornecedor.ativo(),
                fornecedor.assinatura().criadoEm(),
                fornecedor.assinatura().alteradoEm(),
                fornecedor.assinatura().criadoPor(),
                fornecedor.assinatura().alteradoPor(),
                fornecedor.versao());
    }
}
