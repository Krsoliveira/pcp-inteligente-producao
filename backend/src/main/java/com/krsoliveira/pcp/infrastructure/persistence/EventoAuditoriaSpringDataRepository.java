package com.krsoliveira.pcp.infrastructure.persistence;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface EventoAuditoriaSpringDataRepository
        extends JpaRepository<EventoAuditoriaJpaEntity, UUID>, JpaSpecificationExecutor<EventoAuditoriaJpaEntity> {}
