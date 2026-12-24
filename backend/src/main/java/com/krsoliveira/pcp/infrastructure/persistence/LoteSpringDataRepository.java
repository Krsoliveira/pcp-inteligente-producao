package com.krsoliveira.pcp.infrastructure.persistence;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LoteSpringDataRepository
        extends JpaRepository<LoteJpaEntity, UUID>, JpaSpecificationExecutor<LoteJpaEntity> {

    List<LoteJpaEntity> findByOrdemProducaoId(UUID ordemProducaoId);

    List<LoteJpaEntity> findByOrdemProducaoIdIn(Collection<UUID> ordemProducaoIds);

    /** SELECT ... FOR UPDATE: segura a linha do lote até o fim da transação. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT l FROM LoteJpaEntity l WHERE l.id = :id")
    Optional<LoteJpaEntity> buscarParaAtualizar(@Param("id") UUID id);

    @Query("SELECT l FROM LoteJpaEntity l WHERE l.materialId = :materialId "
            + "AND l.status = com.krsoliveira.pcp.domain.lote.StatusLote.DISPONIVEL AND l.saldo > 0 "
            + "ORDER BY l.dataValidade, l.dataFabricacao, l.numeroLote")
    List<LoteJpaEntity> disponiveisPorMaterial(@Param("materialId") UUID materialId);

    List<LoteJpaEntity> findByMaterialId(UUID materialId);

    List<LoteJpaEntity> findByNotaFiscalIdIn(Collection<UUID> notaFiscalIds);

    @Query("SELECT COUNT(l) > 0 FROM LoteJpaEntity l WHERE l.materialId = :materialId "
            + "AND l.numeroLote = :numeroLote AND COALESCE(l.fornecedor, '') = :fornecedor")
    boolean existeLote(
            @Param("materialId") UUID materialId,
            @Param("numeroLote") String numeroLote,
            @Param("fornecedor") String fornecedor);

    /** pg_advisory_xact_lock: liberado automaticamente no fim da transação. */
    @Query(value = "SELECT CAST(pg_advisory_xact_lock(:chave) AS TEXT)", nativeQuery = true)
    String bloquear(@Param("chave") long chave);

    /** Maior número de lote de produção do dia ({@code AAMMDD} + 4 dígitos). */
    @Query("SELECT MAX(l.numeroLote) FROM LoteJpaEntity l WHERE l.ordemProducaoId IS NOT NULL "
            + "AND l.numeroLote LIKE CONCAT(:prefixo, '%')")
    Optional<String> ultimoLoteProducaoDoDia(@Param("prefixo") String prefixo);
}
