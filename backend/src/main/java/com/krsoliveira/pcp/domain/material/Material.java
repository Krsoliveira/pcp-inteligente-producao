package com.krsoliveira.pcp.domain.material;

import com.krsoliveira.pcp.domain.RegraDeNegocioException;
import com.krsoliveira.pcp.domain.auditoria.Assinatura;
import com.krsoliveira.pcp.domain.comum.PrecisaoDeQuantidade;
import com.krsoliveira.pcp.domain.comum.UnidadeDeMedida;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Representa qualquer insumo ou produto gerenciado pelo sistema de PCP:
 * produto acabado, semiacabado ou matéria-prima.
 *
 * Classe de domínio PURA: sem anotações de framework.
 */
public class Material {

    /** O banco guarda até 8 dígitos inteiros. */
    private static final BigDecimal LIMITE_DO_ESTOQUE_MINIMO = new BigDecimal("100000000");

    private final UUID id;
    private final String codigo;
    private final String descricao;
    private final TipoMaterial tipo;
    private final String unidadeDeMedida;
    private final Assinatura assinatura;
    /** Nulo quando o material não tem mínimo. */
    private final BigDecimal estoqueMinimo;

    private final long versao;

    private Material(
            UUID id,
            String codigo,
            String descricao,
            TipoMaterial tipo,
            String unidadeDeMedida,
            Assinatura assinatura,
            BigDecimal estoqueMinimo,
            long versao) {
        this.id = id;
        this.codigo = codigo;
        this.descricao = descricao;
        this.tipo = tipo;
        this.unidadeDeMedida = unidadeDeMedida;
        this.assinatura = assinatura;
        this.estoqueMinimo = estoqueMinimo;
        this.versao = versao;
    }

    /**
     * Fábrica para um material NOVO. Valida todas as invariantes antes de criar — inclusive
     * que o código tem 9 dígitos na faixa do tipo ({@link CodigoMaterial}).
     */
    public static Material criar(
            String codigo, String descricao, TipoMaterial tipo, String unidadeDeMedida, String usuario) {
        if (descricao == null || descricao.isBlank()) {
            throw new RegraDeNegocioException("A descrição do material é obrigatória.");
        }
        if (tipo == null) {
            throw new RegraDeNegocioException("O tipo do material é obrigatório.");
        }
        if (unidadeDeMedida == null || unidadeDeMedida.isBlank()) {
            throw new RegraDeNegocioException("A unidade de medida do material é obrigatória.");
        }
        CodigoMaterial.validar(codigo, tipo);
        return new Material(
                UUID.randomUUID(),
                codigo,
                descricao.trim(),
                tipo,
                UnidadeDeMedida.normalizar(unidadeDeMedida),
                Assinatura.nova(usuario),
                null,
                0);
    }

    /** Define o estoque mínimo, na unidade do material; {@code null} deixa o material sem mínimo. */
    public Material comEstoqueMinimo(BigDecimal quantidade, String usuario) {
        validarEstoqueMinimo(quantidade);
        return new Material(
                id, codigo, descricao, tipo, unidadeDeMedida, assinatura.alterada(usuario), quantidade, versao + 1);
    }

    /**
     * O saldo está abaixo do mínimo? Igual ao mínimo não está, e material sem mínimo nunca está.
     *
     * @param saldoDisponivel só o que pode ser usado: bloqueado e vencido não contam
     */
    public boolean estaAbaixoDoMinimo(BigDecimal saldoDisponivel) {
        return estoqueMinimo != null && saldoDisponivel.compareTo(estoqueMinimo) < 0;
    }

    private static void validarEstoqueMinimo(BigDecimal quantidade) {
        if (quantidade == null) {
            return;
        }
        if (quantidade.signum() <= 0) {
            throw new RegraDeNegocioException("O estoque mínimo deve ser maior que zero.");
        }
        PrecisaoDeQuantidade.exigir(quantidade, "O estoque mínimo");
        if (quantidade.compareTo(LIMITE_DO_ESTOQUE_MINIMO) >= 0) {
            throw new RegraDeNegocioException("O estoque mínimo deve ser menor que 100.000.000.");
        }
    }

    /** Reconstrói um material que nunca teve o mínimo alterado. */
    public static Material reconstituir(
            UUID id,
            String codigo,
            String descricao,
            TipoMaterial tipo,
            String unidadeDeMedida,
            Assinatura assinatura) {
        return reconstituir(id, codigo, descricao, tipo, unidadeDeMedida, assinatura, null, 0);
    }

    /**
     * Reconstrói um material EXISTENTE a partir do banco de dados.
     * Não revalida invariantes.
     */
    public static Material reconstituir(
            UUID id,
            String codigo,
            String descricao,
            TipoMaterial tipo,
            String unidadeDeMedida,
            Assinatura assinatura,
            BigDecimal estoqueMinimo,
            long versao) {
        return new Material(id, codigo, descricao, tipo, unidadeDeMedida, assinatura, estoqueMinimo, versao);
    }

    public UUID getId() {
        return id;
    }

    public String getCodigo() {
        return codigo;
    }

    public String getDescricao() {
        return descricao;
    }

    public TipoMaterial getTipo() {
        return tipo;
    }

    public String getUnidadeDeMedida() {
        return unidadeDeMedida;
    }

    public BigDecimal getEstoqueMinimo() {
        return estoqueMinimo;
    }

    public long getVersao() {
        return versao;
    }

    public Assinatura getAssinatura() {
        return assinatura;
    }

    public Instant getCriadoEm() {
        return assinatura.criadoEm();
    }

    public Instant getAtualizadoEm() {
        return assinatura.alteradoEm();
    }
}
