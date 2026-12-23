package com.krsoliveira.pcp.domain.ordem;

import com.krsoliveira.pcp.domain.auditoria.Pagina;
import com.krsoliveira.pcp.domain.comum.PedidoDePagina;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * PORTA de persistência: o domínio declara O QUE precisa; a infraestrutura
 * decide COMO fazer (JPA/PostgreSQL em produção, memória nos testes).
 *
 * Repare: nenhuma menção a JPA, SQL ou Spring — só tipos do domínio e do Java.
 */
public interface OrdemProducaoRepository {

    OrdemProducao salvar(OrdemProducao ordem);

    Optional<OrdemProducao> buscarPorId(UUID id);

    /**
     * Busca a ordem bloqueando-a até o fim da transação. Todo caso de uso que altera a ordem ou o consumo dela
     * começa por aqui: a segunda requisição simultânea espera a primeira terminar e já lê o estado novo, em vez de
     * passar na mesma checagem (o que gerava dois lotes na conclusão e baixa de saldo em dobro no consumo).
     */
    Optional<OrdemProducao> buscarPorIdParaAtualizar(UUID id);

    List<OrdemProducao> buscarPorIds(Collection<UUID> ids);

    List<OrdemProducao> listarTodas();

    /**
     * Uma página de ordens que atendem ao filtro, na sequência pedida. Empates saem por código: decrescente nas
     * mais recentes, crescente pelo fim planejado.
     */
    Pagina<OrdemProducao> pesquisar(FiltroOrdens filtro, OrdenacaoDeOrdens ordenacao, PedidoDePagina pedido);

    /** Quantas ordens há em cada status; status sem ordens podem ficar de fora do mapa. */
    Map<StatusOrdemProducao, Long> contarPorStatus();

    /** Ordens abertas ({@link StatusOrdemProducao#estaAberta()}) cujo fim planejado já passou em {@code hoje}. */
    long contarAtrasadas(LocalDate hoje);

    /** Ordens cujo fim planejado está entre as datas, inclusive. */
    List<OrdemProducao> listarComFimPlanejadoEntre(LocalDate de, LocalDate ate);

    /**
     * Ordens abertas e atrasadas em {@code hoje}, agrupadas por centro de trabalho: do centro com mais ordens
     * atrasadas para o com menos (empate pelo nome do centro).
     */
    List<AtrasoPorCentro> atrasadasPorCentro(LocalDate hoje);

    boolean existePorCodigo(String codigo);

    long contarTodas();
}
