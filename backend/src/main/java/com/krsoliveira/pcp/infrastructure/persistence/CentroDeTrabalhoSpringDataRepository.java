package com.krsoliveira.pcp.infrastructure.persistence;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface CentroDeTrabalhoSpringDataRepository
        extends JpaRepository<CentroDeTrabalhoJpaEntity, UUID>, JpaSpecificationExecutor<CentroDeTrabalhoJpaEntity> {

    /** SELECT ... FOR SHARE: outras ordens passam; quem quer alterar o centro espera o fim da transação. */
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("SELECT c FROM CentroDeTrabalhoJpaEntity c WHERE c.nome = :nome")
    Optional<CentroDeTrabalhoJpaEntity> buscarParaUso(@Param("nome") String nome);

    /** SELECT ... FOR UPDATE: espera também as ordens que estão usando o centro. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM CentroDeTrabalhoJpaEntity c WHERE c.id = :id")
    Optional<CentroDeTrabalhoJpaEntity> buscarParaAtualizar(@Param("id") UUID id);

    boolean existsByNomeIgnoreCaseAndIdNot(String nome, UUID id);

    /** pg_advisory_xact_lock: liberado automaticamente no fim da transação. */
    @Query(value = "SELECT CAST(pg_advisory_xact_lock(:chave) AS TEXT)", nativeQuery = true)
    String bloquearNomes(@Param("chave") long chave);
}
