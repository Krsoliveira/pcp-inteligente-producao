package com.krsoliveira.pcp.application.ordem;

import com.krsoliveira.pcp.application.lista.ListaTecnicaNaoEncontradaException;
import com.krsoliveira.pcp.application.material.MaterialNaoEncontradoException;
import com.krsoliveira.pcp.domain.RegraDeNegocioException;
import com.krsoliveira.pcp.domain.lista.ListaTecnica;
import com.krsoliveira.pcp.domain.lista.ListaTecnicaRepository;
import com.krsoliveira.pcp.domain.lista.PoliticaDeComponentes;
import com.krsoliveira.pcp.domain.lista.StatusListaTecnica;
import com.krsoliveira.pcp.domain.material.Material;
import com.krsoliveira.pcp.domain.material.MaterialRepository;
import com.krsoliveira.pcp.domain.ordem.TipoOrdem;
import java.util.List;
import java.util.UUID;

/** O que uma versão da lista técnica precisa cumprir para ser usada em uma ordem, ao criar e ao editar. */
class RegrasDaListaNaOrdem {

    private final ListaTecnicaRepository listaTecnicaRepository;
    private final MaterialRepository materialRepository;

    RegrasDaListaNaOrdem(ListaTecnicaRepository listaTecnicaRepository, MaterialRepository materialRepository) {
        this.listaTecnicaRepository = listaTecnicaRepository;
        this.materialRepository = materialRepository;
    }

    /**
     * A versão escolhida precisa ser do material da ordem e estar em uso (ATIVA). Como várias
     * versões podem estar ativas ao mesmo tempo (ADR-0019), a escolha é explícita e validada aqui.
     */
    ListaTecnica exigirVersaoEmUso(UUID listaTecnicaId, UUID materialId) {
        ListaTecnica lista = listaTecnicaRepository
                .buscarPorIdParaUso(listaTecnicaId)
                .orElseThrow(() -> new ListaTecnicaNaoEncontradaException(listaTecnicaId));
        if (!lista.getMaterialId().equals(materialId)) {
            throw new RegraDeNegocioException("A versão da lista técnica escolhida não é do material da ordem.");
        }
        if (lista.getStatus() != StatusListaTecnica.ATIVA) {
            throw new RegraDeNegocioException(
                    "Só versões ativas da lista técnica podem ser usadas em uma ordem. A versão %s está %s."
                            .formatted(lista.getVersao(), lista.getStatus()));
        }
        return lista;
    }

    /**
     * Regra inegociável (ADR-0024): produto acabado só é consumido em ordem do tipo Conversão, que só produz
     * semiacabado.
     */
    void validarConsumoDeProdutoAcabado(ListaTecnica lista, TipoOrdem tipo) {
        Material produzido = buscarMaterial(lista.getMaterialId());
        List<Material> componentes = lista.getItens().stream()
                .map(i -> buscarMaterial(i.getMaterialComponenteId()))
                .toList();
        PoliticaDeComponentes.validarOrdem(produzido, componentes, tipo);
    }

    private Material buscarMaterial(UUID id) {
        return materialRepository.buscarPorId(id).orElseThrow(() -> new MaterialNaoEncontradoException(id));
    }
}
