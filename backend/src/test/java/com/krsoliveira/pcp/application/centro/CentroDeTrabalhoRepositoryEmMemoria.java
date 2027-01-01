package com.krsoliveira.pcp.application.centro;

import com.krsoliveira.pcp.domain.auditoria.Assinatura;
import com.krsoliveira.pcp.domain.auditoria.Pagina;
import com.krsoliveira.pcp.domain.centro.CentroDeTrabalho;
import com.krsoliveira.pcp.domain.centro.CentroDeTrabalhoRepository;
import com.krsoliveira.pcp.domain.centro.FiltroCentros;
import com.krsoliveira.pcp.domain.comum.PedidoDePagina;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class CentroDeTrabalhoRepositoryEmMemoria implements CentroDeTrabalhoRepository {

    private final Map<UUID, CentroDeTrabalho> porId = new HashMap<>();

    public CentroDeTrabalhoRepositoryEmMemoria com(String nome, boolean ativo) {
        salvar(new CentroDeTrabalho(UUID.randomUUID(), nome, null, ativo, Assinatura.nova("sistema"), 0));
        return this;
    }

    @Override
    public void salvar(CentroDeTrabalho centro) {
        porId.put(centro.id(), centro);
    }

    @Override
    public Optional<CentroDeTrabalho> buscarPorNomeParaUso(String nome) {
        return porId.values().stream().filter(c -> c.nome().equals(nome)).findFirst();
    }

    @Override
    public Optional<CentroDeTrabalho> buscarPorId(UUID id) {
        return Optional.ofNullable(porId.get(id));
    }

    @Override
    public Optional<CentroDeTrabalho> buscarPorIdParaAtualizar(UUID id) {
        return buscarPorId(id);
    }

    @Override
    public boolean nomeUsadoPorOutro(String nome, UUID id) {
        return porId.values().stream().anyMatch(c -> c.nome().equalsIgnoreCase(nome) && !c.id().equals(id));
    }

    @Override
    public Pagina<CentroDeTrabalho> pesquisar(FiltroCentros filtro, PedidoDePagina pedido) {
        List<CentroDeTrabalho> todos = porId.values().stream()
                .sorted(Comparator.comparing(CentroDeTrabalho::nome))
                .toList();
        return new Pagina<>(todos, pedido.pagina(), pedido.tamanho(), todos.size());
    }
}
