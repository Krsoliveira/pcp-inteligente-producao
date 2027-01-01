package com.krsoliveira.pcp.domain.ordem;

import com.krsoliveira.pcp.domain.RegraDeNegocioException;
import com.krsoliveira.pcp.domain.auditoria.Assinatura;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/**
 * Categorização de ordens de produção definida pelo usuário.
 * Exemplos: Produção Normal, Manutenção, Revenda, Retrabalho.
 *
 * Diferente do {@link StatusOrdemProducao} (ciclo de vida),
 * o tipo de ordem agrupa ordens em categorias de negócio.
 *
 * Classe de domínio PURA: sem anotações de framework.
 */
public class TipoOrdem {

    /** Usada nas ordens sem tipo ou de tipo ainda sem sigla; nenhum tipo pode tê-la (ADR-0042). */
    public static final String SIGLA_RESERVADA = "OP";
    /** De 2 a 4 letras, sem acento; a caixa é normalizada. */
    public static final String FORMATO_DA_SIGLA = "^[A-Za-z]{2,4}$";

    private final UUID id;
    private String nome;
    private String descricao;
    private String cor;
    /** Início do código das ordens deste tipo; {@code null} enquanto ninguém a definiu. */
    private String sigla;

    private final boolean conversao;
    private Assinatura assinatura;
    /** Soma 1 a cada alteração: quem editou sobre uma versão antiga é recusado (ADR-0034). */
    private long versao;

    private TipoOrdem(
            UUID id,
            String nome,
            String descricao,
            String cor,
            String sigla,
            boolean conversao,
            Assinatura assinatura,
            long versao) {
        this.id = id;
        this.conversao = conversao;
        this.nome = nome;
        this.descricao = descricao;
        this.cor = cor;
        this.sigla = sigla;
        this.assinatura = assinatura;
        this.versao = versao;
    }

    /** Fábrica para um tipo de ordem NOVO, ainda sem sigla. */
    public static TipoOrdem criar(String nome, String descricao, String cor, String usuario) {
        return criar(nome, descricao, cor, null, usuario);
    }

    /**
     * Fábrica para um tipo de ordem NOVO.
     *
     * @param cor   código hexadecimal para badge no frontend (ex.: "#1565c0")
     * @param sigla início do código das ordens do tipo (ex.: "PRD"); {@code null} deixa para definir depois
     */
    public static TipoOrdem criar(String nome, String descricao, String cor, String sigla, String usuario) {
        validarNome(nome);
        validarCor(cor);
        String siglaNormalizada = normalizarSigla(sigla);
        return new TipoOrdem(
                UUID.randomUUID(),
                nome.trim(),
                descricao != null ? descricao.trim() : null,
                cor.trim(),
                siglaNormalizada,
                false,
                Assinatura.nova(usuario),
                0);
    }

    /**
     * Reconstrói um tipo de ordem EXISTENTE a partir do banco de dados.
     */
    public static TipoOrdem reconstituir(UUID id, String nome, String descricao, String cor, Assinatura assinatura) {
        return new TipoOrdem(id, nome, descricao, cor, null, false, assinatura, 0);
    }

    /** Reconstrói um tipo de ordem existente, dizendo se é o tipo de sistema Conversão e em que versão está. */
    public static TipoOrdem reconstituir(
            UUID id,
            String nome,
            String descricao,
            String cor,
            String sigla,
            boolean conversao,
            Assinatura assinatura,
            long versao) {
        return new TipoOrdem(id, nome, descricao, cor, sigla, conversao, assinatura, versao);
    }

    /** Atualiza os dados editáveis do tipo de ordem, mantendo a sigla. */
    public void atualizar(String nome, String descricao, String cor, String usuario) {
        atualizar(nome, descricao, cor, null, true, usuario);
    }

    /**
     * Atualiza os dados editáveis do tipo de ordem.
     *
     * @param sigla     nova sigla; {@code null} mantém a atual
     * @param temOrdens se já existe ordem deste tipo: a sigla definida fica presa aos códigos já emitidos
     */
    public void atualizar(String nome, String descricao, String cor, String sigla, boolean temOrdens, String usuario) {
        if (conversao) {
            throw new RegraDeNegocioException("O tipo Conversão é do sistema e não pode ser alterado.");
        }
        Assinatura alterada = assinatura.alterada(usuario);
        validarNome(nome);
        validarCor(cor);
        String novaSigla = sigla == null ? this.sigla : normalizarSigla(sigla);
        if (!Objects.equals(novaSigla, this.sigla) && !podeAlterarSigla(temOrdens)) {
            throw new RegraDeNegocioException(
                    "A sigla %s não pode ser alterada: já existem ordens deste tipo.".formatted(this.sigla));
        }
        this.nome = nome.trim();
        this.descricao = descricao != null ? descricao.trim() : null;
        this.cor = cor.trim();
        this.sigla = novaSigla;
        this.assinatura = alterada;
        this.versao++;
    }

    /** A sigla muda enquanto não há ordens; o tipo ainda sem sigla pode recebê-la a qualquer momento. */
    public boolean podeAlterarSigla(boolean temOrdens) {
        return !conversao && (sigla == null || !temOrdens);
    }

    /** Maiúsculas e no formato; {@code null} continua {@code null}. */
    public static String normalizarSigla(String sigla) {
        if (sigla == null) {
            return null;
        }
        if (!sigla.matches(FORMATO_DA_SIGLA)) {
            throw new RegraDeNegocioException("A sigla deve ter de 2 a 4 letras, sem acento.");
        }
        String normalizada = sigla.toUpperCase(Locale.ROOT);
        if (SIGLA_RESERVADA.equals(normalizada)) {
            throw new RegraDeNegocioException(
                    "A sigla %s é reservada às ordens sem tipo. Escolha outra.".formatted(SIGLA_RESERVADA));
        }
        return normalizada;
    }

    private static void validarNome(String nome) {
        if (nome == null || nome.isBlank()) {
            throw new RegraDeNegocioException("O nome do tipo de ordem é obrigatório.");
        }
    }

    private static void validarCor(String cor) {
        if (cor == null || cor.isBlank()) {
            throw new RegraDeNegocioException("A cor do tipo de ordem é obrigatória.");
        }
    }

    public UUID getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public String getDescricao() {
        return descricao;
    }
    /** Tipo de sistema que pode consumir produto acabado (e só produz semiacabado). */
    public boolean isConversao() {
        return conversao;
    }

    public String getCor() {
        return cor;
    }

    public String getSigla() {
        return sigla;
    }

    public Assinatura getAssinatura() {
        return assinatura;
    }

    public long getVersao() {
        return versao;
    }

    public Instant getCriadoEm() {
        return assinatura.criadoEm();
    }

    public Instant getAtualizadoEm() {
        return assinatura.alteradoEm();
    }
}
