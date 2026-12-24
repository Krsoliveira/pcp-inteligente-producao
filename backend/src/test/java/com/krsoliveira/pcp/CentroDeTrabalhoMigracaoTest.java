package com.krsoliveira.pcp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A V26 cadastra os centros de trabalho e liga as ordens a eles. O teste migra até a V25, grava ordens "antigas" e só
 * então aplica a V26, como acontece em produção. Sem Spring.
 */
class CentroDeTrabalhoMigracaoTest {

    private static final String MATERIAL = "'00000000-0000-0000-0000-000000000002'";
    private static final String LISTA = "'00000000-0000-0000-0000-000000000003'";
    private static final String CENTROS_DAS_ORDENS = "SELECT centro_de_trabalho FROM ordem_producao ORDER BY codigo";

    @Test
    @DisplayName("CA-09: as ordens mantêm o centro; os nomes delas entram ativos, menos Não informado")
    void preservaOQueExiste() throws SQLException {
        var banco = BancoDeTeste.novoBancoParaMigracao(getClass());
        bancoComOrdensAntigas(banco);

        migrar(banco, "26");

        assertThat(textos(banco, CENTROS_DAS_ORDENS))
                .containsExactly("Usinagem CNC", "Corte", "Corte", "Não informado");
        assertThat(textos(banco, "SELECT nome FROM centro_de_trabalho WHERE ativo"))
                .hasSize(9)
                .contains("Usinagem CNC", "Corte");
        assertThat(textos(banco, "SELECT nome FROM centro_de_trabalho WHERE NOT ativo"))
                .containsExactly("Não informado");
    }

    @Test
    @DisplayName("CA-10: banco vazio nasce com os oito centros ativos")
    void bancoVazio() throws SQLException {
        var banco = BancoDeTeste.novoBancoParaMigracao(getClass());

        migrar(banco, "26");

        assertThat(textos(banco, "SELECT nome FROM centro_de_trabalho WHERE ativo"))
                .containsExactlyInAnyOrder(
                        "Usinagem CNC",
                        "Montagem",
                        "Soldagem MIG/TIG",
                        "Pintura Industrial",
                        "Inspeção de Qualidade",
                        "Fundição Sob Pressão",
                        "Estamparia",
                        "Tratamento Térmico");
    }

    @Test
    @DisplayName("o banco propaga a troca de nome às ordens e recusa ordem em centro não cadastrado")
    void ligacaoComAsOrdens() throws SQLException {
        var banco = BancoDeTeste.novoBancoParaMigracao(getClass());
        bancoComOrdensAntigas(banco);
        migrar(banco, "26");

        executar(banco, "UPDATE centro_de_trabalho SET nome = 'Corte a laser' WHERE nome = 'Corte'");

        assertThat(textos(banco, CENTROS_DAS_ORDENS))
                .containsExactly("Usinagem CNC", "Corte a laser", "Corte a laser", "Não informado");
        assertThatThrownBy(() -> ordem(banco, "OP-5", "Corte"))
                .isInstanceOf(SQLException.class)
                .hasMessageContaining("fk_ordem_producao_centro");
    }

    private static void bancoComOrdensAntigas(BancoDeTeste.ConexaoDeTeste banco) throws SQLException {
        migrar(banco, "25");
        executar(
                banco,
                "INSERT INTO material (id, codigo, descricao, tipo, unidade_de_medida, criado_em, atualizado_em,"
                        + " criado_por, atualizado_por) VALUES (" + MATERIAL
                        + ", '103000001', 'Teste', 'PRODUTO_ACABADO', 'UN',"
                        + " now(), now(), 'teste', 'teste')");
        executar(
                banco,
                "INSERT INTO lista_tecnica (id, material_id, lista_id, numero_lista, versao, status, criada_em,"
                        + " atualizada_em, criada_por, atualizada_por) VALUES (" + LISTA + ", " + MATERIAL + ", "
                        + LISTA
                        + ", 1, 'v1', 'ATIVA', now(), now(), 'teste', 'teste')");
        ordem(banco, "OP-1", "Usinagem CNC");
        ordem(banco, "OP-2", "Corte");
        ordem(banco, "OP-3", "Corte");
        ordem(banco, "OP-4", "Não informado");
    }

    private static void ordem(BancoDeTeste.ConexaoDeTeste banco, String codigo, String centro) throws SQLException {
        executar(
                banco,
                "INSERT INTO ordem_producao (id, codigo, material_id, lista_tecnica_id, centro_de_trabalho,"
                        + " quantidade, inicio_planejado, fim_planejado, status, criada_em, atualizada_em, criada_por,"
                        + " atualizada_por) VALUES (gen_random_uuid(), '" + codigo + "', " + MATERIAL + ", " + LISTA
                        + ", '" + centro
                        + "', 1, current_date, current_date, 'PLANEJADA', now(), now(), 'teste', 'teste')");
    }

    private static void migrar(BancoDeTeste.ConexaoDeTeste banco, String ate) {
        Flyway.configure()
                .dataSource(banco.url(), banco.usuario(), banco.senha())
                .target(ate)
                .load()
                .migrate();
    }

    private static void executar(BancoDeTeste.ConexaoDeTeste banco, String sql) throws SQLException {
        try (Connection c = conectar(banco);
                Statement s = c.createStatement()) {
            s.executeUpdate(sql);
        }
    }

    private static List<String> textos(BancoDeTeste.ConexaoDeTeste banco, String sql) throws SQLException {
        List<String> valores = new ArrayList<>();
        try (Connection c = conectar(banco);
                Statement s = c.createStatement();
                ResultSet r = s.executeQuery(sql)) {
            while (r.next()) {
                valores.add(r.getString(1));
            }
        }
        return valores;
    }

    private static Connection conectar(BancoDeTeste.ConexaoDeTeste banco) throws SQLException {
        return DriverManager.getConnection(banco.url(), banco.usuario(), banco.senha());
    }
}
