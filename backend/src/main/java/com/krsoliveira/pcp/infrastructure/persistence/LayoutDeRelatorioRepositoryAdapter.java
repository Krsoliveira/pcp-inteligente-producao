package com.krsoliveira.pcp.infrastructure.persistence;

import com.krsoliveira.pcp.domain.layout.LayoutDeRelatorio;
import com.krsoliveira.pcp.domain.layout.LayoutDeRelatorioRepository;
import com.krsoliveira.pcp.domain.layout.RelatorioExportavel;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

/** ADAPTADOR: implementa a porta {@link LayoutDeRelatorioRepository} usando JPA/PostgreSQL. */
@Repository
public class LayoutDeRelatorioRepositoryAdapter implements LayoutDeRelatorioRepository {

    private final LayoutDeRelatorioSpringDataRepository springData;

    LayoutDeRelatorioRepositoryAdapter(LayoutDeRelatorioSpringDataRepository springData) {
        this.springData = springData;
    }

    @Override
    public List<LayoutDeRelatorio> listar(UUID usuarioId, RelatorioExportavel relatorio) {
        return springData.listar(usuarioId, relatorio).stream()
                .map(LayoutDeRelatorioJpaEntity::paraDominio)
                .toList();
    }

    @Override
    public Optional<LayoutDeRelatorio> buscar(UUID id, UUID usuarioId) {
        return springData.findByIdAndUsuarioId(id, usuarioId).map(LayoutDeRelatorioJpaEntity::paraDominio);
    }

    @Override
    public void salvar(LayoutDeRelatorio layout) {
        springData.save(LayoutDeRelatorioJpaEntity.deDominio(layout));
    }

    @Override
    public void excluir(LayoutDeRelatorio layout) {
        springData.deleteById(layout.id());
    }
}
