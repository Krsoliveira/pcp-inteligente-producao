package com.krsoliveira.pcp.infrastructure.web.dto;

import com.krsoliveira.pcp.domain.centro.CentroDeTrabalho;
import java.time.Instant;
import java.util.UUID;

/** @param versao devolvida na alteração para recusar a edição feita sobre dados antigos (ADR-0034) */
public record CentroDeTrabalhoResponse(
        UUID id,
        String nome,
        String descricao,
        boolean ativo,
        Instant criadoEm,
        Instant atualizadoEm,
        String criadoPor,
        String atualizadoPor,
        long versao) {

    public static CentroDeTrabalhoResponse de(CentroDeTrabalho centro) {
        return new CentroDeTrabalhoResponse(
                centro.id(),
                centro.nome(),
                centro.descricao(),
                centro.ativo(),
                centro.assinatura().criadoEm(),
                centro.assinatura().alteradoEm(),
                centro.assinatura().criadoPor(),
                centro.assinatura().alteradoPor(),
                centro.versao());
    }
}
