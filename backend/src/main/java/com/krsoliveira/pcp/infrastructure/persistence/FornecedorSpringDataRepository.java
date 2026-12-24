package com.krsoliveira.pcp.infrastructure.persistence;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface FornecedorSpringDataRepository extends JpaRepository<FornecedorJpaEntity, UUID> {

    /** SELECT ... FOR SHARE: outras notas passam; quem quer alterar o fornecedor espera o fim da transação. */
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("SELECT f FROM FornecedorJpaEntity f WHERE f.nome = :nome")
    Optional<FornecedorJpaEntity> buscarParaUso(@Param("nome") String nome);
}
