package com.krsoliveira.pcp.infrastructure.persistence;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MaterialSpringDataRepository
        extends JpaRepository<MaterialJpaEntity, UUID>, JpaSpecificationExecutor<MaterialJpaEntity> {

    Optional<MaterialJpaEntity> findByCodigo(String codigo);

    /** SELECT ... FOR UPDATE. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT m FROM MaterialJpaEntity m WHERE m.id = :id")
    Optional<MaterialJpaEntity> buscarParaAtualizar(@Param("id") UUID id);

    @Query(
            value =
                    "SELECT unidade_de_medida FROM material UNION SELECT unidade_de_medida FROM item_lista_tecnica ORDER BY 1",
            nativeQuery = true)
    List<String> listarUnidadesDeMedida();

    /** pg_advisory_xact_lock: liberado automaticamente no fim da transação. */
    @Query(value = "SELECT CAST(pg_advisory_xact_lock(:chave) AS TEXT)", nativeQuery = true)
    String bloquearFaixaDeCodigo(@Param("chave") long chave);

    @Query("SELECT MAX(m.codigo) FROM MaterialJpaEntity m WHERE m.codigo LIKE CONCAT(:prefixo, '%')")
    Optional<String> ultimoCodigoComPrefixo(@Param("prefixo") String prefixo);
}
