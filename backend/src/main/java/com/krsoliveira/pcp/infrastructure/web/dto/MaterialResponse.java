package com.krsoliveira.pcp.infrastructure.web.dto;

import com.krsoliveira.pcp.domain.material.Material;
import com.krsoliveira.pcp.domain.material.TipoMaterial;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record MaterialResponse(
        UUID id,
        String codigo,
        String descricao,
        TipoMaterial tipo,
        String unidadeDeMedida,
        Instant criadoEm,
        Instant atualizadoEm,
        String criadoPor,
        String atualizadoPor,
        BigDecimal estoqueMinimo,
        long versao
) {
    public static MaterialResponse de(Material material) {
        return new MaterialResponse(
                material.getId(),
                material.getCodigo(),
                material.getDescricao(),
                material.getTipo(),
                material.getUnidadeDeMedida(),
                material.getCriadoEm(),
                material.getAtualizadoEm(),
                material.getAssinatura().criadoPor(),
                material.getAssinatura().alteradoPor(),
                material.getEstoqueMinimo(),
                material.getVersao()
        );
    }
}
