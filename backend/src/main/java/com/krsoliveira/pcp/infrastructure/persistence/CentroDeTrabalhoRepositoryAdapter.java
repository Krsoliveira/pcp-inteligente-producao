package com.krsoliveira.pcp.infrastructure.persistence;

import com.krsoliveira.pcp.domain.centro.CentroDeTrabalho;
import com.krsoliveira.pcp.domain.centro.CentroDeTrabalhoRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/** ADAPTADOR: implementa a porta {@link CentroDeTrabalhoRepository} usando JPA/PostgreSQL. */
@Repository
public class CentroDeTrabalhoRepositoryAdapter implements CentroDeTrabalhoRepository {

    private final CentroDeTrabalhoSpringDataRepository springData;

    public CentroDeTrabalhoRepositoryAdapter(CentroDeTrabalhoSpringDataRepository springData) {
        this.springData = springData;
    }

    @Override
    public Optional<CentroDeTrabalho> buscarPorNomeParaUso(String nome) {
        return springData.buscarParaUso(nome).map(CentroDeTrabalhoJpaEntity::paraDominio);
    }
}
