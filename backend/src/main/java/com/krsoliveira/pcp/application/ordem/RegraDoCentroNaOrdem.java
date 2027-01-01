package com.krsoliveira.pcp.application.ordem;

import com.krsoliveira.pcp.domain.RegraDeNegocioException;
import com.krsoliveira.pcp.domain.centro.CentroDeTrabalho;
import com.krsoliveira.pcp.domain.centro.CentroDeTrabalhoRepository;

/** O que um centro de trabalho precisa cumprir para ser escolhido em uma ordem, ao criar e ao editar. */
class RegraDoCentroNaOrdem {

    private final CentroDeTrabalhoRepository centroRepository;

    RegraDoCentroNaOrdem(CentroDeTrabalhoRepository centroRepository) {
        this.centroRepository = centroRepository;
    }

    void exigirCentroAtivo(String nome) {
        if (nome == null || nome.isBlank()) {
            throw new RegraDeNegocioException("O centro de trabalho é obrigatório.");
        }
        CentroDeTrabalho centro = centroRepository
                .buscarPorNomeParaUso(nome.trim())
                .orElseThrow(() -> new RegraDeNegocioException(
                        "O centro de trabalho \"%s\" não está cadastrado.".formatted(nome.trim())));
        if (!centro.ativo()) {
            throw new RegraDeNegocioException(
                    "O centro de trabalho \"%s\" está desativado. Escolha outro.".formatted(centro.nome()));
        }
    }
}
