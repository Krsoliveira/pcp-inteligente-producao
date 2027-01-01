package com.krsoliveira.pcp.infrastructure.persistence;

import com.krsoliveira.pcp.domain.auditoria.Pagina;
import com.krsoliveira.pcp.domain.centro.CentroDeTrabalho;
import com.krsoliveira.pcp.domain.centro.CentroDeTrabalhoRepository;
import com.krsoliveira.pcp.domain.centro.FiltroCentros;
import com.krsoliveira.pcp.domain.comum.PedidoDePagina;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;

/** ADAPTADOR: implementa a porta {@link CentroDeTrabalhoRepository} usando JPA/PostgreSQL. */
@Repository
public class CentroDeTrabalhoRepositoryAdapter implements CentroDeTrabalhoRepository {

    /** Chave do bloqueio consultivo que põe em fila quem confere se um nome está livre. */
    private static final long CHAVE_BLOQUEIO_NOMES = 7_400_000L;

    private final CentroDeTrabalhoSpringDataRepository springData;

    public CentroDeTrabalhoRepositoryAdapter(CentroDeTrabalhoSpringDataRepository springData) {
        this.springData = springData;
    }

    @Override
    public Optional<CentroDeTrabalho> buscarPorNomeParaUso(String nome) {
        return springData.buscarParaUso(nome).map(CentroDeTrabalhoJpaEntity::paraDominio);
    }

    @Override
    public void salvar(CentroDeTrabalho centro) {
        springData.save(CentroDeTrabalhoJpaEntity.deDominio(centro));
    }

    @Override
    public Optional<CentroDeTrabalho> buscarPorId(UUID id) {
        return springData.findById(id).map(CentroDeTrabalhoJpaEntity::paraDominio);
    }

    @Override
    public Optional<CentroDeTrabalho> buscarPorIdParaAtualizar(UUID id) {
        return springData.buscarParaAtualizar(id).map(CentroDeTrabalhoJpaEntity::paraDominio);
    }

    @Override
    public boolean nomeUsadoPorOutro(String nome, UUID id) {
        springData.bloquearNomes(CHAVE_BLOQUEIO_NOMES);
        return springData.existsByNomeIgnoreCaseAndIdNot(nome, id);
    }

    @Override
    public Pagina<CentroDeTrabalho> pesquisar(FiltroCentros filtro, PedidoDePagina pedido) {
        Specification<CentroDeTrabalhoJpaEntity> criterios = (centro, consulta, cb) -> {
            List<Predicate> condicoes = new ArrayList<>();
            if (filtro.busca() != null) {
                condicoes.add(
                        cb.like(cb.lower(centro.get("nome")), PesquisaJpa.contem(filtro.busca()), PesquisaJpa.ESCAPE));
            }
            if (filtro.ativo() != null) {
                condicoes.add(cb.equal(centro.get("ativo"), filtro.ativo()));
            }
            return cb.and(condicoes.toArray(new Predicate[0]));
        };
        Page<CentroDeTrabalhoJpaEntity> pagina = springData.findAll(
                criterios, PesquisaJpa.pagina(pedido.pagina(), pedido.tamanho(), Sort.by("nome", "id")));
        return new Pagina<>(
                pagina.getContent().stream()
                        .map(CentroDeTrabalhoJpaEntity::paraDominio)
                        .toList(),
                pedido.pagina(),
                pedido.tamanho(),
                pagina.getTotalElements());
    }
}
