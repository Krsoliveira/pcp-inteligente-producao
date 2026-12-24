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
 * A V30 cadastra os fornecedores e liga as notas e os lotes a eles. O teste migra até a V29, grava notas "antigas" e só
 * então aplica a V30, como acontece em produção. Sem Spring.
 */
class FornecedorMigracaoTest {

    private static final String MATERIAL = "'00000000-0000-0000-0000-000000000002'";
    private static final String DAS_NOTAS = "SELECT fornecedor FROM nota_fiscal_entrada ORDER BY numero";
    private static final String DOS_LOTES = "SELECT fornecedor FROM lote ORDER BY numero_lote";
    private static final String CADASTRADOS = "SELECT nome FROM fornecedor WHERE ativo AND cnpj IS NULL";

    @Test
    @DisplayName("CA-09: notas e lotes mantêm o texto; cada grafia vira um fornecedor ativo, sem CNPJ")
    void preservaOQueExiste() throws SQLException {
        var banco = BancoDeTeste.novoBancoParaMigracao(getClass());
        bancoComNotasAntigas(banco);

        migrar(banco, "30");

        assertThat(textos(banco, DAS_NOTAS))
                .containsExactly("Aços Brasil Ltda", "AÇOS BRASIL LTDA", "Aços Brasil Ltda");
        assertThat(textos(banco, DOS_LOTES))
                .containsExactly("Aços Brasil Ltda", "AÇOS BRASIL LTDA", "Aços Brasil Ltda");
        assertThat(textos(banco, CADASTRADOS)).containsExactlyInAnyOrder("Aços Brasil Ltda", "AÇOS BRASIL LTDA");
    }

    @Test
    @DisplayName("CA-09: num banco vazio, o cadastro nasce vazio")
    void bancoVazio() throws SQLException {
        var banco = BancoDeTeste.novoBancoParaMigracao(getClass());

        migrar(banco, "30");

        assertThat(textos(banco, "SELECT nome FROM fornecedor")).isEmpty();
    }

    @Test
    @DisplayName("o banco propaga a troca de nome a notas e lotes, e recusa nota de fornecedor não cadastrado")
    void ligacaoComNotasELotes() throws SQLException {
        var banco = BancoDeTeste.novoBancoParaMigracao(getClass());
        bancoComNotasAntigas(banco);
        migrar(banco, "30");

        executar(banco, "UPDATE fornecedor SET nome = 'Aços BR' WHERE nome = 'Aços Brasil Ltda'");

        assertThat(textos(banco, DAS_NOTAS)).containsExactly("Aços BR", "AÇOS BRASIL LTDA", "Aços BR");
        assertThat(textos(banco, DOS_LOTES)).containsExactly("Aços BR", "AÇOS BRASIL LTDA", "Aços BR");
        assertThatThrownBy(() -> notaComLote(banco, 4, "Aços Brasil Ltda"))
                .isInstanceOf(SQLException.class)
                .hasMessageContaining("fk_nota_fiscal_fornecedor");
    }

    private static void bancoComNotasAntigas(BancoDeTeste.ConexaoDeTeste banco) throws SQLException {
        migrar(banco, "29");
        executar(
                banco,
                "INSERT INTO material (id, codigo, descricao, tipo, unidade_de_medida, criado_em, atualizado_em,"
                        + " criado_por, atualizado_por) VALUES (" + MATERIAL
                        + ", '110000001', 'Teste', 'MATERIA_PRIMA', 'KG',"
                        + " now(), now(), 'teste', 'teste')");
        notaComLote(banco, 1, "Aços Brasil Ltda");
        notaComLote(banco, 2, "AÇOS BRASIL LTDA");
        notaComLote(banco, 3, "Aços Brasil Ltda");
    }

    private static void notaComLote(BancoDeTeste.ConexaoDeTeste banco, int numero, String fornecedor)
            throws SQLException {
        String nota = "'00000000-0000-0000-0000-00000000010" + numero + "'";
        executar(
                banco,
                "INSERT INTO nota_fiscal_entrada (id, fornecedor, numero, data_emissao, data_recebimento, criado_em,"
                        + " atualizado_em, criado_por, atualizado_por) VALUES (" + nota + ", '" + fornecedor + "', 'NF-"
                        + numero
                        + "', current_date, current_date, now(), now(), 'teste', 'teste')");
        executar(
                banco,
                "INSERT INTO lote (id, numero_lote, material_id, quantidade, saldo, unidade_de_medida,"
                        + " data_fabricacao, data_validade, status, criado_em, atualizado_em, criado_por, atualizado_por, fornecedor,"
                        + " nota_fiscal, data_emissao_nf, data_recebimento, nota_fiscal_entrada_id) VALUES (gen_random_uuid(), 'L-"
                        + numero + "', " + MATERIAL
                        + ", 10, 10, 'KG', current_date, current_date + 30, 'DISPONIVEL', now(), now(),"
                        + " 'teste', 'teste', '" + fornecedor + "', 'NF-" + numero + "', current_date, current_date, "
                        + nota + ")");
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
