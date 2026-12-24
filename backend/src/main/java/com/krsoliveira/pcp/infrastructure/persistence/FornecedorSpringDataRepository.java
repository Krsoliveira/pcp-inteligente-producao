package com.krsoliveira.pcp.infrastructure.persistence;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface FornecedorSpringDataRepository
        extends JpaRepository<FornecedorJpaEntity, UUID>, JpaSpecificationExecutor<FornecedorJpaEntity> {

    /** SELECT ... FOR SHARE: outras notas passam; quem quer alterar o fornecedor espera o fim da transação. */
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("SELECT f FROM FornecedorJpaEntity f WHERE f.nome = :nome")
    Optional<FornecedorJpaEntity> buscarParaUso(@Param("nome") String nome);

    boolean existsByNomeIgnoreCaseAndIdNot(String nome, UUID id);

    boolean existsByCnpjAndIdNot(String cnpj, UUID id);

    /** pg_advisory_xact_lock: liberado automaticamente no fim da transação. */
    @Query(value = "SELECT CAST(pg_advisory_xact_lock(:chave) AS TEXT)", nativeQuery = true)
    String bloquearCadastro(@Param("chave") long chave);
}
