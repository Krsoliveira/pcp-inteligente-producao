package com.krsoliveira.pcp.domain.layout;

import com.krsoliveira.pcp.domain.RegraDeNegocioException;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

/**
 * Colunas e orientação que uma pessoa guardou para exportar um relatório em PDF. Não guarda filtros nem período.
 *
 * @param usuarioId dono: só ele consulta, altera e exclui
 * @param colunas   chaves na ordem escolhida; quais existem é assunto da tela
 * @param versao    soma 1 a cada alteração: quem editou sobre uma versão antiga é recusado (ADR-0034)
 */
public record LayoutDeRelatorio(
        UUID id,
        UUID usuarioId,
        RelatorioExportavel relatorio,
        String nome,
        List<String> colunas,
        OrientacaoDaPagina orientacao,
        long versao) {

    public static final int TAMANHO_MAXIMO_DO_NOME = 60;
    public static final int MAXIMO_DE_COLUNAS = 30;
    public static final int MAXIMO_POR_RELATORIO = 20;
    /** Identificador curto, como "fimPlanejado". */
    public static final String FORMATO_DA_COLUNA = "[a-zA-Z][a-zA-Z0-9]{0,39}";

    public LayoutDeRelatorio {
        nome = nomeValido(nome);
        colunas = colunasValidas(colunas);
        if (orientacao == null) {
            throw new RegraDeNegocioException("A orientação da página é obrigatória.");
        }
    }

    public static LayoutDeRelatorio criar(
            UUID usuarioId,
            RelatorioExportavel relatorio,
            String nome,
            List<String> colunas,
            OrientacaoDaPagina orientacao) {
        return new LayoutDeRelatorio(UUID.randomUUID(), usuarioId, relatorio, nome, colunas, orientacao, 0);
    }

    /** O dono e o relatório não mudam. */
    public LayoutDeRelatorio alterar(String novoNome, List<String> novasColunas, OrientacaoDaPagina novaOrientacao) {
        return new LayoutDeRelatorio(id, usuarioId, relatorio, novoNome, novasColunas, novaOrientacao, versao + 1);
    }

    public boolean temOMesmoNomeDe(LayoutDeRelatorio outro) {
        return nome.equalsIgnoreCase(outro.nome);
    }

    private static String nomeValido(String nome) {
        if (nome == null || nome.isBlank()) {
            throw new RegraDeNegocioException("O nome do layout é obrigatório.");
        }
        String limpo = nome.trim();
        if (limpo.length() > TAMANHO_MAXIMO_DO_NOME) {
            throw new RegraDeNegocioException(
                    "O nome do layout deve ter no máximo %d caracteres.".formatted(TAMANHO_MAXIMO_DO_NOME));
        }
        return limpo;
    }

    private static List<String> colunasValidas(List<String> colunas) {
        if (colunas == null || colunas.isEmpty() || colunas.size() > MAXIMO_DE_COLUNAS) {
            throw new RegraDeNegocioException("O layout deve ter de 1 a %d colunas.".formatted(MAXIMO_DE_COLUNAS));
        }
        if (colunas.stream().anyMatch(coluna -> coluna == null || !coluna.matches(FORMATO_DA_COLUNA))) {
            throw new RegraDeNegocioException("O layout tem uma coluna inválida.");
        }
        if (new HashSet<>(colunas).size() < colunas.size()) {
            throw new RegraDeNegocioException("O layout não pode repetir colunas.");
        }
        return List.copyOf(colunas);
    }
}
