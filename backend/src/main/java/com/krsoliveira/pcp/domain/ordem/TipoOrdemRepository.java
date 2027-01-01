package com.krsoliveira.pcp.domain.ordem;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Porta de persistência para a entidade {@link TipoOrdem}.
 * A implementação fica na camada de infraestrutura.
 */
public interface TipoOrdemRepository {

    TipoOrdem salvar(TipoOrdem tipoOrdem);

    Optional<TipoOrdem> buscarPorId(UUID id);

    /** Busca travando o registro até o fim da transação (SELECT ... FOR UPDATE), para editar sem corrida. */
    Optional<TipoOrdem> buscarPorIdParaAtualizar(UUID id);

    /** Busca para gerar o código da ordem (SELECT ... FOR SHARE): a sigla não muda até o fim da transação. */
    Optional<TipoOrdem> buscarPorIdParaUso(UUID id);

    List<TipoOrdem> listarTodos();

    boolean existePorNome(String nome);

    /** @param sigla já em maiúsculas */
    boolean existePorSigla(String sigla);

    boolean temOrdens(UUID id);

    /** Tipos que já têm ao menos uma ordem, em uma consulta só (para a listagem). */
    Set<UUID> idsComOrdens();
}
