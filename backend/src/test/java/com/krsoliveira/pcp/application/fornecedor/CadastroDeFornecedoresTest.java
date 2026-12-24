package com.krsoliveira.pcp.application.fornecedor;

import com.krsoliveira.pcp.application.comum.TrilhaDeAuditoriaEmMemoria;
import com.krsoliveira.pcp.domain.RegraDeNegocioException;
import com.krsoliveira.pcp.domain.auditoria.AcaoAuditoria;
import com.krsoliveira.pcp.domain.fornecedor.Fornecedor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Cadastrar e consultar um fornecedor. */
class CadastroDeFornecedoresTest {

    private static final String CNPJ = "12.ABC.345/01DE-35";
    private static final String CNPJ_GRAVADO = "12ABC34501DE35";

    private final FornecedorRepositoryEmMemoria fornecedores = new FornecedorRepositoryEmMemoria();
    private final TrilhaDeAuditoriaEmMemoria trilha = new TrilhaDeAuditoriaEmMemoria();
    private final CadastrarFornecedor cadastrar = new CadastrarFornecedor(fornecedores, trilha.execucao());

    @Test
    @DisplayName("nasce ativo, na versão 0, sem os espaços em volta; o CNPJ é opcional")
    void cadastra() {
        Fornecedor fornecedor = cadastrar(" Metais Sul ", " ");

        assertThat(fornecedores.buscarPorId(fornecedor.id())).contains(fornecedor);
        assertThat(fornecedor.nome()).isEqualTo("Metais Sul");
        assertThat(fornecedor.cnpj()).isNull();
        assertThat(fornecedor.ativo()).isTrue();
        assertThat(fornecedor.versao()).isZero();
        assertThat(fornecedor.assinatura().criadoPor()).isEqualTo(TrilhaDeAuditoriaEmMemoria.USUARIO_TESTE);
    }

    @Test
    @DisplayName("CA-01: nome repetido, em branco ou longo demais é recusado, mesmo que o outro esteja desativado")
    void nomeInvalido() {
        fornecedores.com("Metais Sul", false);

        assertThatThrownBy(() -> cadastrar("metais sul ", null)).isInstanceOf(FornecedorJaCadastradoException.class);
        assertThatThrownBy(() -> cadastrar(" ", null)).isInstanceOf(RegraDeNegocioException.class);
        assertThatThrownBy(() -> cadastrar("x".repeat(151), null)).isInstanceOf(RegraDeNegocioException.class);
        assertThat(cadastrar("x".repeat(150), null).nome()).hasSize(150);
    }

    @Test
    @DisplayName("CA-02: o CNPJ repetido é recusado, escrito com ou sem pontuação")
    void cnpjRepetido() {
        assertThat(cadastrar("Metais Sul", CNPJ).cnpj()).isEqualTo(CNPJ_GRAVADO);

        assertThatThrownBy(() -> cadastrar("Tintas Norte", CNPJ_GRAVADO)).isInstanceOf(FornecedorJaCadastradoException.class);
        assertThatThrownBy(() -> cadastrar("Tintas Norte", CNPJ)).isInstanceOf(FornecedorJaCadastradoException.class)
                .hasMessage("Já existe um fornecedor com este CNPJ.");
        assertThat(fornecedores.listarTodos()).hasSize(1);
    }

    @Test
    @DisplayName("CA-11: o cadastro gera um evento com o responsável, o nome e o CNPJ")
    void evento() {
        cadastrar("Metais Sul", CNPJ);

        assertThat(trilha.eventos(AcaoAuditoria.CRIADO)).singleElement().satisfies(e -> {
            assertThat(e.getUsuario()).isEqualTo(TrilhaDeAuditoriaEmMemoria.USUARIO_TESTE);
            assertThat(e.getDetalhes()).containsEntry("nome", "Metais Sul").containsEntry("cnpj", CNPJ_GRAVADO);
        });
    }

    @Test
    @DisplayName("fornecedor inexistente é recusado na consulta")
    void inexistente() {
        UUID id = UUID.randomUUID();

        assertThatThrownBy(() -> new ConsultarFornecedores(fornecedores).porId(id))
                .isInstanceOf(FornecedorNaoEncontradoException.class);
    }

    private Fornecedor cadastrar(String nome, String cnpj) {
        return cadastrar.executar(new CadastrarFornecedor.Comando(nome, cnpj));
    }
}
