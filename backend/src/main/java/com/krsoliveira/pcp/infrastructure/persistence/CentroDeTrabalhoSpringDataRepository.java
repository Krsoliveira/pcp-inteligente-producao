package com.krsoliveira.pcp.infrastructure.persistence;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface CentroDeTrabalhoSpringDataRepository extends JpaRepository<CentroDeTrabalhoJpaEntity, UUID> {

    /** SELECT ... FOR SHARE: outras ordens passam; quem quer alterar o centro espera o fim da transação. */
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("SELECT c FROM CentroDeTrabalhoJpaEntity c WHERE c.nome = :nome")
    Optional<CentroDeTrabalhoJpaEntity> buscarParaUso(@Param("nome") String nome);
}
