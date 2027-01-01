package com.krsoliveira.pcp.application.fornecedor;

import com.krsoliveira.pcp.domain.auditoria.Assinatura;
import com.krsoliveira.pcp.domain.auditoria.Pagina;
import com.krsoliveira.pcp.domain.comum.PedidoDePagina;
import com.krsoliveira.pcp.domain.fornecedor.FiltroFornecedores;
import com.krsoliveira.pcp.domain.fornecedor.Fornecedor;
import com.krsoliveira.pcp.domain.fornecedor.FornecedorRepository;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class FornecedorRepositoryEmMemoria implements FornecedorRepository {

    private final Map<UUID, Fornecedor> porId = new HashMap<>();

    public FornecedorRepositoryEmMemoria com(String nome, boolean ativo) {
        salvar(new Fornecedor(UUID.randomUUID(), nome, null, ativo, Assinatura.nova("sistema"), 0));
        return this;
    }

    public List<Fornecedor> listarTodos() {
        return List.copyOf(porId.values());
    }

    @Override
    public Optional<Fornecedor> buscarPorNomeParaUso(String nome) {
        return porId.values().stream().filter(f -> f.nome().equals(nome)).findFirst();
    }

    @Override
    public void salvar(Fornecedor fornecedor) {
        porId.put(fornecedor.id(), fornecedor);
    }

    @Override
    public Optional<Fornecedor> buscarPorId(UUID id) {
        return Optional.ofNullable(porId.get(id));
    }

    @Override
    public Optional<Fornecedor> buscarPorIdParaAtualizar(UUID id) {
        return buscarPorId(id);
    }

    @Override
    public Optional<Fornecedor> buscarOutroComNome(String nome, UUID id) {
        return porId.values().stream()
                .filter(f -> f.nome().equalsIgnoreCase(nome) && !f.id().equals(id))
                .findFirst();
    }

    @Override
    public Optional<Fornecedor> buscarOutroComCnpj(String cnpj, UUID id) {
        return porId.values().stream()
                .filter(f -> cnpj.equals(f.cnpj()) && !f.id().equals(id))
                .findFirst();
    }

    @Override
    public Pagina<Fornecedor> pesquisar(FiltroFornecedores filtro, PedidoDePagina pedido) {
        throw new UnsupportedOperationException("A pesquisa é provada no banco real.");
    }
}
