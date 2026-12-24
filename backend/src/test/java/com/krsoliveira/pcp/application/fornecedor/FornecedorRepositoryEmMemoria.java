package com.krsoliveira.pcp.application.fornecedor;

import com.krsoliveira.pcp.domain.auditoria.Assinatura;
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
        salvar(new Fornecedor(UUID.randomUUID(), nome, ativo, Assinatura.nova("sistema"), 0));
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
}
