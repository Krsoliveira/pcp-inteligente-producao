package com.krsoliveira.pcp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** A V28 num banco que já tem materiais, como acontece em produção. Sem Spring. */
class EstoqueMinimoMigracaoTest {

    private static final String INSERIR_COMO_O_CODIGO_ANTERIOR = "INSERT INTO material (id, codigo, descricao, tipo,"
            + " unidade_de_medida, criado_em, atualizado_em, criado_por, atualizado_por) VALUES (gen_random_uuid(), '%s', 'Aço',"
            + " 'MATERIA_PRIMA', 'KG', now(), now(), 'teste', 'teste')";

    @Test
    @DisplayName(
            "CA-10: os materiais continuam iguais, sem mínimo; o código anterior ainda grava; zero é recusado no banco")
    void preservaOsMateriais() throws SQLException {
        var banco = BancoDeTeste.novoBancoParaMigracao(getClass());
        migrar(banco, "27");
        executar(banco, INSERIR_COMO_O_CODIGO_ANTERIOR.formatted("110000001"));
        String antes = texto(
                banco,
                "SELECT concat_ws('|', id, codigo, descricao, tipo, unidade_de_medida, criado_em,"
                        + " atualizado_em, criado_por, atualizado_por) FROM material");

        migrar(banco, "28");

        assertThat(texto(
                        banco,
                        "SELECT concat_ws('|', id, codigo, descricao, tipo, unidade_de_medida, criado_em,"
                                + " atualizado_em, criado_por, atualizado_por) FROM material"))
                .isEqualTo(antes);
        executar(banco, INSERIR_COMO_O_CODIGO_ANTERIOR.formatted("110000002"));
        assertThat(texto(banco, "SELECT count(*) FROM material WHERE estoque_minimo IS NULL AND versao = 0"))
                .isEqualTo("2");
        assertThatThrownBy(() -> executar(banco, "UPDATE material SET estoque_minimo = 0"))
                .isInstanceOf(SQLException.class)
                .hasMessageContaining("ck_material_estoque_minimo");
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

    private static String texto(BancoDeTeste.ConexaoDeTeste banco, String sql) throws SQLException {
        try (Connection c = conectar(banco);
                Statement s = c.createStatement();
                ResultSet r = s.executeQuery(sql)) {
            r.next();
            return r.getString(1);
        }
    }

    private static Connection conectar(BancoDeTeste.ConexaoDeTeste banco) throws SQLException {
        return DriverManager.getConnection(banco.url(), banco.usuario(), banco.senha());
    }
}
