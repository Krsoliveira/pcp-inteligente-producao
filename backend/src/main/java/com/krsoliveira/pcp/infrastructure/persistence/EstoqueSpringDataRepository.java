package com.krsoliveira.pcp.infrastructure.persistence;

import com.krsoliveira.pcp.domain.material.TipoMaterial;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Leitura do estoque: as contas sobre os lotes, feitas no banco. Toda consulta usa as mesmas expressões, para a lista,
 * o filtro e os alertas nunca discordarem. Material sem lote entra pelo LEFT JOIN, com as contas zeradas.
 */
interface EstoqueSpringDataRepository extends Repository<MaterialJpaEntity, UUID> {

    /** O lote conta como saldo: disponível e dentro da validade. */
    String UTILIZAVEL = "l.status = com.krsoliveira.pcp.domain.lote.StatusLote.DISPONIVEL AND l.dataValidade >= :hoje";

    String SALDO_DISPONIVEL = "SUM(CASE WHEN " + UTILIZAVEL + " THEN l.saldo ELSE 0 END)";
    String PROXIMO_VENCIMENTO = "MIN(CASE WHEN " + UTILIZAVEL + " AND l.saldo > 0 THEN l.dataValidade ELSE NULL END)";

    /** Na ordem dos campos de {@link com.krsoliveira.pcp.domain.estoque.PosicaoEstoque}, depois do material. */
    String POSICAO = SALDO_DISPONIVEL + ", "
            + "SUM(CASE WHEN " + UTILIZAVEL + " AND l.saldo > 0 THEN 1 ELSE 0 END), "
            + "SUM(CASE WHEN l.saldo > 0 AND (l.status <> com.krsoliveira.pcp.domain.lote.StatusLote.DISPONIVEL "
            + "         OR l.dataValidade < :hoje) THEN l.saldo ELSE 0 END), "
            + PROXIMO_VENCIMENTO + ", MAX(l.criadoEm), COUNT(l) ";

    String MATERIAIS_COM_LOTES = "FROM MaterialJpaEntity m LEFT JOIN LoteJpaEntity l ON l.materialId = m.id ";

    String FILTRADOS = MATERIAIS_COM_LOTES
            + "WHERE m.tipo IN :tipos AND (LOWER(m.descricao) LIKE :descricao ESCAPE '\\' OR m.codigo LIKE :codigo) "
            + "GROUP BY m.id, m.codigo, m.estoqueMinimo "
            + "HAVING (:somenteComSaldo = FALSE OR " + SALDO_DISPONIVEL + " > 0) "
            + "AND (:abaixoDoMinimo = FALSE OR " + SALDO_DISPONIVEL + " < m.estoqueMinimo) ";

    @Query("SELECT l.materialId, " + POSICAO + "FROM LoteJpaEntity l GROUP BY l.materialId")
    List<Object[]> posicoes(@Param("hoje") LocalDate hoje);

    @Query("SELECT l.materialId, " + POSICAO
            + "FROM LoteJpaEntity l WHERE l.materialId = :materialId GROUP BY l.materialId")
    List<Object[]> posicaoDe(@Param("materialId") UUID materialId, @Param("hoje") LocalDate hoje);

    @Query(
            value = "SELECT m.id, " + POSICAO + FILTRADOS + "ORDER BY MAX(l.criadoEm) DESC NULLS LAST, m.codigo",
            countQuery = "SELECT COUNT(*) FROM (SELECT m.id AS id " + FILTRADOS + ") filtrados")
    Page<Object[]> pesquisar(
            @Param("tipos") Collection<TipoMaterial> tipos,
            @Param("descricao") String descricao,
            @Param("codigo") String codigo,
            @Param("somenteComSaldo") boolean somenteComSaldo,
            @Param("abaixoDoMinimo") boolean abaixoDoMinimo,
            @Param("hoje") LocalDate hoje,
            Pageable pagina);

    /** Uma linha só: total de materiais, vencendo, matérias-primas sem saldo e abaixo do mínimo. */
    @Query("SELECT COUNT(*), "
            + "COUNT(CASE WHEN p.vencimento <= :limiteDeVencimento THEN 1 END), "
            + "COUNT(CASE WHEN p.tipo = com.krsoliveira.pcp.domain.material.TipoMaterial.MATERIA_PRIMA AND p.saldo <= 0 THEN 1 END), "
            + "COUNT(CASE WHEN p.saldo < p.minimo THEN 1 END) "
            + "FROM (SELECT m.tipo AS tipo, m.estoqueMinimo AS minimo, " + SALDO_DISPONIVEL + " AS saldo, "
            + PROXIMO_VENCIMENTO + " AS vencimento " + MATERIAIS_COM_LOTES
            + "GROUP BY m.id, m.tipo, m.estoqueMinimo) p")
    List<Object[]> resumo(@Param("hoje") LocalDate hoje, @Param("limiteDeVencimento") LocalDate limiteDeVencimento);
}
