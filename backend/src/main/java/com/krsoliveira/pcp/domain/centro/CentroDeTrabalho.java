package com.krsoliveira.pcp.domain.centro;

import com.krsoliveira.pcp.domain.RegraDeNegocioException;
import com.krsoliveira.pcp.domain.auditoria.Assinatura;
import java.util.UUID;

/**
 * Posto ou linha de produção que executa ordens. A ordem guarda o nome dele (ADR-0043).
 *
 * @param versao soma 1 a cada alteração: quem editou sobre uma versão antiga é recusado (ADR-0034)
 */
public record CentroDeTrabalho(
        UUID id, String nome, String descricao, boolean ativo, Assinatura assinatura, long versao) {

    public static final int TAMANHO_MAXIMO_DO_NOME = 60;
    public static final int TAMANHO_MAXIMO_DA_DESCRICAO = 200;

    /** Um centro novo nasce ativo. */
    public static CentroDeTrabalho criar(String nome, String descricao, String usuario) {
        return new CentroDeTrabalho(
                UUID.randomUUID(), nomeValido(nome), descricaoValida(descricao), true, Assinatura.nova(usuario), 0);
    }

    public CentroDeTrabalho alterar(String novoNome, String novaDescricao, String usuario) {
        return new CentroDeTrabalho(
                id,
                nomeValido(novoNome),
                descricaoValida(novaDescricao),
                ativo,
                assinatura.alterada(usuario),
                versao + 1);
    }

    /** Deixa de ser oferecido a ordens novas; as que já o usam seguem até a conclusão. */
    public CentroDeTrabalho desativar(String usuario) {
        if (!ativo) {
            throw new RegraDeNegocioException("O centro de trabalho \"%s\" já está desativado.".formatted(nome));
        }
        return comSituacao(false, usuario);
    }

    public CentroDeTrabalho reativar(String usuario) {
        if (ativo) {
            throw new RegraDeNegocioException("O centro de trabalho \"%s\" já está ativo.".formatted(nome));
        }
        return comSituacao(true, usuario);
    }

    private CentroDeTrabalho comSituacao(boolean novaSituacao, String usuario) {
        return new CentroDeTrabalho(id, nome, descricao, novaSituacao, assinatura.alterada(usuario), versao + 1);
    }

    private static String nomeValido(String nome) {
        if (nome == null || nome.isBlank()) {
            throw new RegraDeNegocioException("O nome do centro de trabalho é obrigatório.");
        }
        return ate(nome.trim(), TAMANHO_MAXIMO_DO_NOME, "O nome");
    }

    /** Em branco é o mesmo que sem descrição. */
    private static String descricaoValida(String descricao) {
        return descricao == null || descricao.isBlank()
                ? null
                : ate(descricao.trim(), TAMANHO_MAXIMO_DA_DESCRICAO, "A descrição");
    }

    private static String ate(String texto, int maximo, String campo) {
        if (texto.length() > maximo) {
            throw new RegraDeNegocioException(
                    "%s do centro de trabalho deve ter no máximo %d caracteres.".formatted(campo, maximo));
        }
        return texto;
    }
}
