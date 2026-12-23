package com.krsoliveira.pcp.application.ordem;

import com.krsoliveira.pcp.domain.ordem.TipoOrdem;
import com.krsoliveira.pcp.domain.ordem.TipoOrdemRepository;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Caso de uso: consultar tipos de ordem cadastrados.
 */
public class ConsultarTiposOrdem {

    private final TipoOrdemRepository tipoOrdemRepository;

    public ConsultarTiposOrdem(TipoOrdemRepository tipoOrdemRepository) {
        this.tipoOrdemRepository = tipoOrdemRepository;
    }

    public List<TipoOrdem> listarTodos() {
        return tipoOrdemRepository.listarTodos();
    }

    /** Tipos que já têm ordens: neles, a sigla definida não muda mais (ADR-0042). */
    public Set<UUID> idsComOrdens() {
        return tipoOrdemRepository.idsComOrdens();
    }

    public boolean temOrdens(UUID id) {
        return tipoOrdemRepository.temOrdens(id);
    }

    public TipoOrdem porId(UUID id) {
        return tipoOrdemRepository.buscarPorId(id)
                .orElseThrow(() -> new TipoOrdemNaoEncontradoException(id));
    }
}
