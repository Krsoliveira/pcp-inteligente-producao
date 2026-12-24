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
 * A V24 acrescenta a sigla ao tipo de ordem. O teste migra até a V23, grava um tipo e uma ordem "antigos" e só então
 * aplica a V24, como acontece em produção. Sem Spring.
 */
class SiglaDoTipoDeOrdemMigracaoTest {

    private static final String TIPO = "'00000000-0000-0000-0000-000000000001'";
    private static final String MATERIAL = "'00000000-0000-0000-0000-000000000002'";
    private static final String LISTA = "'00000000-0000-0000-0000-000000000003'";

    @Test
    @DisplayName("CA-10: as ordens mantêm o código, a Conversão recebe CNV e os demais tipos ficam sem sigla")
    void preservaOQueExiste() throws SQLException {
        var banco = BancoDeTeste.novoBancoParaMigracao(getClass());
        migrar(banco, "23");
        executar(
                banco,
                "INSERT INTO tipo_ordem (id, nome, cor, criado_em, atualizado_em, criado_por, atualizado_por)"
                        + " VALUES (" + TIPO + ", 'Antigo', '#1565c0', now(), now(), 'teste', 'teste')");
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
        executar(
                banco,
                "INSERT INTO ordem_producao (id, codigo, material_id, lista_tecnica_id, tipo_ordem_id,"
                        + " centro_de_trabalho, quantidade, inicio_planejado, fim_planejado, status, criada_em, atualizada_em,"
                        + " criada_por, atualizada_por) VALUES (gen_random_uuid(), 'OP-2025-0377', " + MATERIAL + ", "
                        + LISTA
                        + ", " + TIPO
                        + ", 'Usinagem', 1, current_date, current_date, 'PLANEJADA', now(), now(), 'teste', 'teste')");

        migrar(banco, "24");

        assertThat(textos(banco, "SELECT codigo FROM ordem_producao")).containsExactly("OP-2025-0377");
        assertThat(textos(banco, "SELECT sigla FROM tipo_ordem WHERE conversao"))
                .containsExactly("CNV");
        assertThat(textos(banco, "SELECT sigla FROM tipo_ordem WHERE NOT conversao"))
                .containsExactly((String) null);
    }

    @Test
    @DisplayName("CA-06: o próprio banco recusa sigla repetida, reservada ou fora do formato")
    void bancoRecusaSiglaInvalida() throws SQLException {
        var banco = BancoDeTeste.novoBancoParaMigracao(getClass());
        migrar(banco, "24");

        for (String sigla : List.of("CNV", "OP", "prd", "P", "P1")) {
            assertThatThrownBy(() -> executar(
                            banco,
                            "INSERT INTO tipo_ordem (id, nome, cor, criado_em, atualizado_em,"
                                    + " criado_por, atualizado_por, sigla) VALUES (" + TIPO
                                    + ", 'Novo', '#1565c0', now(), now(), 'teste',"
                                    + " 'teste', '" + sigla + "')"))
                    .as(sigla)
                    .isInstanceOf(SQLException.class)
                    .hasMessageContaining("tipo_ordem_sigla");
        }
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
