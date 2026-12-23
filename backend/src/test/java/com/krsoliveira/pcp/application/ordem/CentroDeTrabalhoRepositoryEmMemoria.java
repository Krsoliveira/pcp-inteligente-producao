package com.krsoliveira.pcp.application.ordem;

import com.krsoliveira.pcp.domain.centro.CentroDeTrabalho;
import com.krsoliveira.pcp.domain.centro.CentroDeTrabalhoRepository;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

class CentroDeTrabalhoRepositoryEmMemoria implements CentroDeTrabalhoRepository {

    private final Map<String, CentroDeTrabalho> porNome = new HashMap<>();

    CentroDeTrabalhoRepositoryEmMemoria com(String nome, boolean ativo) {
        porNome.put(nome, new CentroDeTrabalho(UUID.randomUUID(), nome, ativo));
        return this;
    }

    @Override
    public Optional<CentroDeTrabalho> buscarPorNomeParaUso(String nome) {
        return Optional.ofNullable(porNome.get(nome));
    }
}
