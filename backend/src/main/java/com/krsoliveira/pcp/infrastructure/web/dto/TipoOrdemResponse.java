package com.krsoliveira.pcp.infrastructure.web.dto;

import com.krsoliveira.pcp.domain.ordem.TipoOrdem;

import java.time.Instant;
import java.util.UUID;

public record TipoOrdemResponse(UUID id,
                                String nome,
                                String descricao,
                                String cor,
                                String sigla,
                                // Falso quando a sigla já está presa a ordens criadas, ou no tipo de sistema (ADR-0042).
                                boolean siglaEditavel,
                                boolean conversao,
                                Instant criadoEm,
                                Instant atualizadoEm,
                                String criadoPor,
                                String atualizadoPor,
                                // Devolvida na alteração para recusar a edição feita sobre dados antigos (ADR-0034).
                                long versao) {

    public static TipoOrdemResponse de(TipoOrdem tipo, boolean temOrdens) {
        return new TipoOrdemResponse(
                tipo.getId(),
                tipo.getNome(),
                tipo.getDescricao(),
                tipo.getCor(),
                tipo.getSigla(),
                tipo.podeAlterarSigla(temOrdens),
                tipo.isConversao(),
                tipo.getCriadoEm(),
                tipo.getAtualizadoEm(),
                tipo.getAssinatura().criadoPor(),
                tipo.getAssinatura().alteradoPor(),
                tipo.getVersao());
    }
}
