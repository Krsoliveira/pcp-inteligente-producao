package com.krsoliveira.pcp.infrastructure.persistence;

import com.krsoliveira.pcp.domain.auditoria.Pagina;
import com.krsoliveira.pcp.domain.comum.PedidoDePagina;
import com.krsoliveira.pcp.domain.ordem.AtrasoPorCentro;
import com.krsoliveira.pcp.domain.ordem.FiltroOrdens;
import com.krsoliveira.pcp.domain.ordem.OrdemProducao;
import com.krsoliveira.pcp.domain.ordem.OrdemProducaoRepository;
import com.krsoliveira.pcp.domain.ordem.OrdenacaoDeOrdens;
import com.krsoliveira.pcp.domain.ordem.StatusOrdemProducao;
import jakarta.persistence.criteria.Predicate;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;

/**
 * ADAPTADOR: implementa a porta {@link OrdemProducaoRepository} (declarada no
 * domínio) usando JPA/PostgreSQL. O domínio não sabe que esta classe existe.
 */
@Repository
public class OrdemProducaoRepositoryAdapter implements OrdemProducaoRepository {

    private final OrdemProducaoSpringDataRepository springData;

    public OrdemProducaoRepositoryAdapter(OrdemProducaoSpringDataRepository springData) {
        this.springData = springData;
    }

    @Override
    public OrdemProducao salvar(OrdemProducao ordem) {
        return springData.save(OrdemProducaoJpaEntity.deDominio(ordem)).paraDominio();
    }

    @Override
    public Optional<OrdemProducao> buscarPorId(UUID id) {
        return springData.findById(id).map(OrdemProducaoJpaEntity::paraDominio);
    }

    @Override
    public Optional<OrdemProducao> buscarPorIdParaAtualizar(UUID id) {
        return springData.buscarParaAtualizar(id).map(OrdemProducaoJpaEntity::paraDominio);
    }

    @Override
    public List<OrdemProducao> buscarPorIds(Collection<UUID> ids) {
        if (ids.isEmpty()) return List.of();
        return springData.findAllById(ids).stream()
                .map(OrdemProducaoJpaEntity::paraDominio)
                .toList();
    }

    @Override
    public List<OrdemProducao> listarTodas() {
        return springData.findAll().stream()
                .map(OrdemProducaoJpaEntity::paraDominio)
                .toList();
    }

    @Override
    public Pagina<OrdemProducao> pesquisar(FiltroOrdens filtro, OrdenacaoDeOrdens ordenacao, PedidoDePagina pedido) {
        Specification<OrdemProducaoJpaEntity> criterios = (ordem, consulta, cb) -> {
            List<Predicate> condicoes = new ArrayList<>();
            if (filtro.status() != null) {
                condicoes.add(cb.equal(ordem.get("status"), filtro.status()));
            }
            if (filtro.de() != null) {
                condicoes.add(cb.greaterThanOrEqualTo(ordem.get("inicioPlanejado"), filtro.de()));
            }
            if (filtro.ate() != null) {
                condicoes.add(cb.lessThanOrEqualTo(ordem.get("inicioPlanejado"), filtro.ate()));
            }
            if (filtro.atrasadasEm() != null) {
                condicoes.add(ordem.get("status").in(statusAbertos()));
                condicoes.add(cb.lessThan(ordem.get("fimPlanejado"), filtro.atrasadasEm()));
            }
            if (filtro.centroDeTrabalho() != null) {
                condicoes.add(cb.equal(ordem.get("centroDeTrabalho"), filtro.centroDeTrabalho()));
            }
            if (filtro.fimDe() != null) {
                condicoes.add(cb.greaterThanOrEqualTo(ordem.get("fimPlanejado"), filtro.fimDe()));
            }
            if (filtro.fimAte() != null) {
                condicoes.add(cb.lessThanOrEqualTo(ordem.get("fimPlanejado"), filtro.fimAte()));
            }
            if (filtro.busca() != null) {
                condicoes.add(
                        cb.like(cb.lower(ordem.get("codigo")), PesquisaJpa.contem(filtro.busca()), PesquisaJpa.ESCAPE));
            }
            return cb.and(condicoes.toArray(new Predicate[0]));
        };
        Sort sequencia = switch (ordenacao) {
            case MAIS_RECENTES -> Sort.by(Sort.Order.desc("criadaEm"), Sort.Order.desc("codigo"));
            case FIM_PLANEJADO -> Sort.by(Sort.Order.asc("fimPlanejado"), Sort.Order.asc("codigo"));
        };

        Page<OrdemProducaoJpaEntity> pagina =
                springData.findAll(criterios, PesquisaJpa.pagina(pedido.pagina(), pedido.tamanho(), sequencia));

        return new Pagina<>(
                pagina.getContent().stream()
                        .map(OrdemProducaoJpaEntity::paraDominio)
                        .toList(),
                pedido.pagina(),
                pedido.tamanho(),
                pagina.getTotalElements());
    }

    @Override
    public Map<StatusOrdemProducao, Long> contarPorStatus() {
        Map<StatusOrdemProducao, Long> contagem = new EnumMap<>(StatusOrdemProducao.class);
        for (Object[] linha : springData.contarAgrupadoPorStatus()) {
            contagem.put((StatusOrdemProducao) linha[0], (Long) linha[1]);
        }
        return contagem;
    }

    @Override
    public long contarAtrasadas(LocalDate hoje) {
        return springData.countByStatusInAndFimPlanejadoBefore(statusAbertos(), hoje);
    }

    private static List<StatusOrdemProducao> statusAbertos() {
        return Arrays.stream(StatusOrdemProducao.values())
                .filter(StatusOrdemProducao::estaAberta)
                .toList();
    }

    @Override
    public List<OrdemProducao> listarComFimPlanejadoEntre(LocalDate de, LocalDate ate) {
        return springData.findByFimPlanejadoBetween(de, ate).stream()
                .map(OrdemProducaoJpaEntity::paraDominio)
                .toList();
    }

    @Override
    public List<AtrasoPorCentro> atrasadasPorCentro(LocalDate hoje) {
        return springData.atrasadasAgrupadasPorCentro(statusAbertos(), hoje).stream()
                .map(linha -> new AtrasoPorCentro((String) linha[0], (Long) linha[1], (LocalDate) linha[2]))
                .toList();
    }

    @Override
    public boolean existePorCodigo(String codigo) {
        return springData.existsByCodigo(codigo);
    }

    @Override
    public long contarTodas() {
        return springData.count();
    }
}
