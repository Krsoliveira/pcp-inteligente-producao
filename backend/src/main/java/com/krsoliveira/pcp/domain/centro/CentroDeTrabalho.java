package com.krsoliveira.pcp.domain.centro;

import java.util.UUID;

/** Posto ou linha de produção que executa ordens. A ordem guarda o nome dele (ADR-0043). */
public record CentroDeTrabalho(UUID id, String nome, boolean ativo) {
}
