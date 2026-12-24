package com.krsoliveira.pcp.domain.material;

import com.krsoliveira.pcp.domain.auditoria.Pagina;
import com.krsoliveira.pcp.domain.comum.PedidoDePagina;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Porta de saída: contrato de persistência para {@link Material}.
 * Implementada pela camada de infraestrutura.
 */
public interface MaterialRepository {

    void salvar(Material material);

    Optional<Material> buscarPorId(UUID id);

    /** O material, bloqueado até o fim da transação: duas edições simultâneas entram em fila (ADR-0034). */
    Optional<Material> buscarPorIdParaAtualizar(UUID id);

    /** Os materiais destes ids numa consulta só (evita uma busca por linha ao montar uma lista). */
    List<Material> buscarPorIds(Collection<UUID> ids);

    Optional<Material> buscarPorCodigo(String codigo);

    List<Material> listarTodos();

    /** As unidades de medida já cadastradas (em materiais e em itens de lista técnica), sem repetição e em ordem alfabética. */
    List<String> listarUnidadesDeMedida();

    /** Uma página de materiais que atendem ao filtro, dos cadastrados mais recentemente para os mais antigos. */
    Pagina<Material> pesquisar(FiltroMateriais filtro, PedidoDePagina pedido);

    /**
     * Próximo código livre na faixa do tipo ({@link CodigoMaterial}). A implementação
     * garante que dois cadastros simultâneos do mesmo tipo não recebam o mesmo código —
     * deve ser chamada dentro da transação que grava o material.
     */
    String proximoCodigo(TipoMaterial tipo);
}
