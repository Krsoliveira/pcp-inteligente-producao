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

/** A V29 num banco que já tem usuários, como acontece em produção. Sem Spring. */
class LayoutDeRelatorioMigracaoTest {

    private static final String INSERIR =
            "INSERT INTO layout_de_relatorio (id, usuario_id, relatorio, nome, colunas, orientacao)"
                    + " SELECT gen_random_uuid(), id, 'ESTOQUE', '%s', %s, 'RETRATO' FROM usuario LIMIT 1";

    @Test
    @DisplayName(
            "não muda os usuários; o banco recusa nome repetido e layout sem colunas; os layouts somem com o usuário")
    void criaATabela() throws SQLException {
        var banco = BancoDeTeste.novoBancoParaMigracao(getClass());
        migrar(banco, "28");
        executar(
                banco,
                "INSERT INTO usuario (id, nome, email, senha_hash, perfil_id, criado_em)"
                        + " SELECT gen_random_uuid(), 'Ana', 'ana@pcp.com', 'hash', id, now() FROM perfil_acesso LIMIT 1");
        String antes = texto(banco, "SELECT u::text FROM usuario u");

        migrar(banco, "29");

        assertThat(texto(banco, "SELECT u::text FROM usuario u")).isEqualTo(antes);
        executar(banco, INSERIR.formatted("Semanal", "ARRAY['codigo']"));
        assertThatThrownBy(() -> executar(banco, INSERIR.formatted("SEMANAL", "ARRAY['codigo']")))
                .isInstanceOf(SQLException.class)
                .hasMessageContaining("uq_layout_de_relatorio_nome");
        assertThatThrownBy(() -> executar(banco, INSERIR.formatted("Vazio", "'{}'")))
                .isInstanceOf(SQLException.class)
                .hasMessageContaining("ck_layout_de_relatorio_colunas");

        executar(banco, "DELETE FROM usuario");
        assertThat(texto(banco, "SELECT count(*) FROM layout_de_relatorio")).isEqualTo("0");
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
