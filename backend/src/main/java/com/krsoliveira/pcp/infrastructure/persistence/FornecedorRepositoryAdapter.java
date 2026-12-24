package com.krsoliveira.pcp.infrastructure.persistence;

import com.krsoliveira.pcp.domain.auditoria.Pagina;
import com.krsoliveira.pcp.domain.comum.PedidoDePagina;
import com.krsoliveira.pcp.domain.fornecedor.FiltroFornecedores;
import com.krsoliveira.pcp.domain.fornecedor.Fornecedor;
import com.krsoliveira.pcp.domain.fornecedor.FornecedorRepository;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;

/** ADAPTADOR: implementa a porta {@link FornecedorRepository} usando JPA/PostgreSQL. */
@Repository
public class FornecedorRepositoryAdapter implements FornecedorRepository {

    /** Chave do bloqueio consultivo que põe em fila quem confere se um nome ou um CNPJ está livre. */
    private static final long CHAVE_BLOQUEIO_CADASTRO = 7_500_000L;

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

    @Override
    public Optional<Fornecedor> buscarPorId(UUID id) {
        return springData.findById(id).map(FornecedorJpaEntity::paraDominio);
    }

    @Override
    public Optional<Fornecedor> buscarPorIdParaAtualizar(UUID id) {
        return springData.buscarParaAtualizar(id).map(FornecedorJpaEntity::paraDominio);
    }

    @Override
    public Optional<Fornecedor> buscarOutroComNome(String nome, UUID id) {
        springData.bloquearCadastro(CHAVE_BLOQUEIO_CADASTRO);
        return springData.findFirstByNomeIgnoreCaseAndIdNot(nome, id).map(FornecedorJpaEntity::paraDominio);
    }

    @Override
    public Optional<Fornecedor> buscarOutroComCnpj(String cnpj, UUID id) {
        springData.bloquearCadastro(CHAVE_BLOQUEIO_CADASTRO);
        return springData.findFirstByCnpjAndIdNot(cnpj, id).map(FornecedorJpaEntity::paraDominio);
    }

    @Override
    public Pagina<Fornecedor> pesquisar(FiltroFornecedores filtro, PedidoDePagina pedido) {
        Specification<FornecedorJpaEntity> criterios = (fornecedor, consulta, cb) -> {
            List<Predicate> condicoes = new ArrayList<>();
            if (filtro.busca() != null) {
                Predicate noNome = cb.like(
                        cb.lower(fornecedor.get("nome")), PesquisaJpa.contem(filtro.busca()), PesquisaJpa.ESCAPE);
                String trechoDoCnpj = filtro.buscaNoCnpj();
                condicoes.add(
                        trechoDoCnpj.isEmpty()
                                ? noNome
                                : cb.or(
                                        noNome,
                                        cb.like(
                                                cb.lower(fornecedor.get("cnpj")),
                                                PesquisaJpa.contem(trechoDoCnpj),
                                                PesquisaJpa.ESCAPE)));
            }
            if (filtro.ativo() != null) {
                condicoes.add(cb.equal(fornecedor.get("ativo"), filtro.ativo()));
            }
            return cb.and(condicoes.toArray(new Predicate[0]));
        };
        Page<FornecedorJpaEntity> pagina = springData.findAll(
                criterios, PesquisaJpa.pagina(pedido.pagina(), pedido.tamanho(), Sort.by("nome", "id")));
        return new Pagina<>(
                pagina.getContent().stream()
                        .map(FornecedorJpaEntity::paraDominio)
                        .toList(),
                pedido.pagina(),
                pedido.tamanho(),
                pagina.getTotalElements());
    }
}
