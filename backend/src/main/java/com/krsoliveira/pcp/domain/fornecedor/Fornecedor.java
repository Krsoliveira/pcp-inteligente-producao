package com.krsoliveira.pcp.domain.fornecedor;

import com.krsoliveira.pcp.domain.RegraDeNegocioException;
import com.krsoliveira.pcp.domain.auditoria.Assinatura;
import java.util.UUID;

/**
 * Empresa de quem se compra material. A nota fiscal e o lote guardam o nome dela (ADR-0050).
 *
 * @param cnpj opcional; só os 14 caracteres, sem pontuação
 * @param versao soma 1 a cada alteração: quem editou sobre uma versão antiga é recusado (ADR-0034)
 */
public record Fornecedor(UUID id, String nome, String cnpj, boolean ativo, Assinatura assinatura, long versao) {

    public static final int TAMANHO_MAXIMO_DO_NOME = 150;

    /** Um fornecedor novo nasce ativo. */
    public static Fornecedor criar(String nome, String cnpj, String usuario) {
        return new Fornecedor(
                UUID.randomUUID(), nomeValido(nome), Cnpj.validar(cnpj), true, Assinatura.nova(usuario), 0);
    }

    public Fornecedor alterar(String novoNome, String novoCnpj, String usuario) {
        return new Fornecedor(
                id, nomeValido(novoNome), Cnpj.validar(novoCnpj), ativo, assinatura.alterada(usuario), versao + 1);
    }

    /** Deixa de ser aceito em notas novas; as notas e os lotes que já existem não mudam. */
    public Fornecedor desativar(String usuario) {
        if (!ativo) {
            throw new RegraDeNegocioException("O fornecedor \"%s\" já está desativado.".formatted(nome));
        }
        return comSituacao(false, usuario);
    }

    public Fornecedor reativar(String usuario) {
        if (ativo) {
            throw new RegraDeNegocioException("O fornecedor \"%s\" já está ativo.".formatted(nome));
        }
        return comSituacao(true, usuario);
    }

    private Fornecedor comSituacao(boolean novaSituacao, String usuario) {
        return new Fornecedor(id, nome, cnpj, novaSituacao, assinatura.alterada(usuario), versao + 1);
    }

    private static String nomeValido(String nome) {
        if (nome == null || nome.isBlank()) {
            throw new RegraDeNegocioException("O nome do fornecedor é obrigatório.");
        }
        String limpo = nome.trim();
        if (limpo.length() > TAMANHO_MAXIMO_DO_NOME) {
            throw new RegraDeNegocioException(
                    "O nome do fornecedor deve ter no máximo %d caracteres.".formatted(TAMANHO_MAXIMO_DO_NOME));
        }
        return limpo;
    }
}
