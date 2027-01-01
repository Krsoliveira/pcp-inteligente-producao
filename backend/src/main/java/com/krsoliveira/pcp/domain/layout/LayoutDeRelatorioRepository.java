package com.krsoliveira.pcp.domain.layout;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** PORTA de persistência dos layouts. Toda leitura exige o dono: não há como buscar o layout de outra pessoa por engano. */
public interface LayoutDeRelatorioRepository {

    /** Em ordem alfabética. */
    List<LayoutDeRelatorio> listar(UUID usuarioId, RelatorioExportavel relatorio);

    Optional<LayoutDeRelatorio> buscar(UUID id, UUID usuarioId);

    void salvar(LayoutDeRelatorio layout);

    void excluir(LayoutDeRelatorio layout);
}
