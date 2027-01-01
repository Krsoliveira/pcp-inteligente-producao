package com.krsoliveira.pcp.domain.consumo;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Porta de persistência para a entidade {@link ConsumoMaterial}.
 * A implementação fica na camada de infraestrutura.
 */
public interface ConsumoMaterialRepository {

    ConsumoMaterial salvar(ConsumoMaterial consumo);

    List<ConsumoMaterial> salvarTodos(List<ConsumoMaterial> consumos);

    Optional<ConsumoMaterial> buscarPorId(UUID id);

    List<ConsumoMaterial> buscarPorIds(Collection<UUID> ids);

    List<ConsumoMaterial> listarPorOrdemProducao(UUID ordemProducaoId);

    /** Os consumos de várias ordens de uma vez (evita uma consulta por ordem nos relatórios). */
    List<ConsumoMaterial> listarPorOrdensProducao(Collection<UUID> ordemProducaoIds);

    /** Remove a linha de um item não planejado que foi estornado (ADR-0041). */
    void excluir(UUID id);

    /** Remove o consumo planejado da ordem, para refazê-lo quando a quantidade ou a lista técnica muda. */
    void excluirDaOrdem(UUID ordemProducaoId);
}
