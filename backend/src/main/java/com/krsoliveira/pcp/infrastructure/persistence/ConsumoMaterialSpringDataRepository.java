package com.krsoliveira.pcp.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ConsumoMaterialSpringDataRepository extends JpaRepository<ConsumoMaterialJpaEntity, UUID> {

    List<ConsumoMaterialJpaEntity> findByOrdemProducaoId(UUID ordemProducaoId);

    List<ConsumoMaterialJpaEntity> findByOrdemProducaoIdIn(Collection<UUID> ordemProducaoIds);

    /** Um comando só, em vez de uma exclusão por linha. */
    @Modifying
    @Query("DELETE FROM ConsumoMaterialJpaEntity c WHERE c.ordemProducaoId = :ordemId")
    void excluirDaOrdem(@Param("ordemId") UUID ordemId);
}
