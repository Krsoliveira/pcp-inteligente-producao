package com.krsoliveira.pcp.application.ordem;

import com.krsoliveira.pcp.domain.ordem.TipoOrdem;
import com.krsoliveira.pcp.domain.ordem.TipoOrdemRepository;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public class TipoOrdemRepositoryEmMemoria implements TipoOrdemRepository {

    private final Map<UUID, TipoOrdem> dados = new HashMap<>();
    private final Set<UUID> comOrdens = new HashSet<>();

    @Override
    public TipoOrdem salvar(TipoOrdem tipoOrdem) {
        dados.put(tipoOrdem.getId(), tipoOrdem);
        return tipoOrdem;
    }

    @Override
    public Optional<TipoOrdem> buscarPorId(UUID id) {
        return Optional.ofNullable(dados.get(id));
    }

    @Override
    public Optional<TipoOrdem> buscarPorIdParaAtualizar(UUID id) {
        return buscarPorId(id);
    }

    @Override
    public Optional<TipoOrdem> buscarPorIdParaUso(UUID id) {
        return buscarPorId(id);
    }

    @Override
    public List<TipoOrdem> listarTodos() {
        return new ArrayList<>(dados.values());
    }

    @Override
    public boolean existePorNome(String nome) {
        return dados.values().stream()
                .anyMatch(t -> t.getNome().equalsIgnoreCase(nome));
    }

    @Override
    public boolean existePorSigla(String sigla) {
        return dados.values().stream().anyMatch(t -> sigla.equals(t.getSigla()));
    }

    @Override
    public boolean temOrdens(UUID id) {
        return comOrdens.contains(id);
    }

    @Override
    public Set<UUID> idsComOrdens() {
        return Set.copyOf(comOrdens);
    }

    /** Simula a existência de ordens do tipo. */
    public void marcarComOrdens(UUID id) {
        comOrdens.add(id);
    }
}
