package com.krsoliveira.pcp.infrastructure.persistence;

import com.krsoliveira.pcp.domain.fornecedor.Fornecedor;
import com.krsoliveira.pcp.domain.fornecedor.FornecedorRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/** ADAPTADOR: implementa a porta {@link FornecedorRepository} usando JPA/PostgreSQL. */
@Repository
public class FornecedorRepositoryAdapter implements FornecedorRepository {

    private final FornecedorSpringDataRepository springData;

    public FornecedorRepositoryAdapter(FornecedorSpringDataRepository springData) {
        this.springData = springData;
    }

    @Override
    public Optional<Fornecedor> buscarPorNomeParaUso(String nome) {
        return springData.buscarParaUso(nome).map(FornecedorJpaEntity::paraDominio);
    }

    @Override
    public void salvar(Fornecedor fornecedor) {
        springData.save(FornecedorJpaEntity.deDominio(fornecedor));
    }
}
