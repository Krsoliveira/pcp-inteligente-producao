package com.krsoliveira.pcp.infrastructure.persistence;

import com.krsoliveira.pcp.domain.layout.RelatorioExportavel;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface LayoutDeRelatorioSpringDataRepository extends JpaRepository<LayoutDeRelatorioJpaEntity, UUID> {

    @Query("SELECT l FROM LayoutDeRelatorioJpaEntity l WHERE l.usuarioId = :usuarioId AND l.relatorio = :relatorio "
            + "ORDER BY LOWER(l.nome)")
    List<LayoutDeRelatorioJpaEntity> listar(
            @Param("usuarioId") UUID usuarioId, @Param("relatorio") RelatorioExportavel relatorio);

    Optional<LayoutDeRelatorioJpaEntity> findByIdAndUsuarioId(UUID id, UUID usuarioId);
}
