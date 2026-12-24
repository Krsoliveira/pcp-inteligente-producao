package com.krsoliveira.pcp.application.fornecedor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.krsoliveira.pcp.application.comum.EdicaoConcorrenteException;
import com.krsoliveira.pcp.application.comum.TrilhaDeAuditoriaEmMemoria;
import com.krsoliveira.pcp.domain.RegraDeNegocioException;
import com.krsoliveira.pcp.domain.auditoria.AcaoAuditoria;
import com.krsoliveira.pcp.domain.fornecedor.Fornecedor;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Cadastrar, editar, desativar e reativar um fornecedor. */
class CadastroDeFornecedoresTest {

    private static final String CNPJ = "12.ABC.345/01DE-35";
    private static final String CNPJ_GRAVADO = "12ABC34501DE35";

    private final FornecedorRepositoryEmMemoria fornecedores = new FornecedorRepositoryEmMemoria();
    private final TrilhaDeAuditoriaEmMemoria trilha = new TrilhaDeAuditoriaEmMemoria();
    private final CadastrarFornecedor cadastrar = new CadastrarFornecedor(fornecedores, trilha.execucao());
    private final EditarFornecedor editar = new EditarFornecedor(fornecedores, trilha.execucao());
    private final SituacaoDoFornecedor situacao = new SituacaoDoFornecedor(fornecedores, trilha.execucao());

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
        situacao.desativar(cadastrar("Metais Sul", null).id());

        assertThatThrownBy(() -> cadastrar("metais sul ", null)).isInstanceOf(FornecedorJaCadastradoException.class);
        assertThatThrownBy(() -> cadastrar(" ", null)).isInstanceOf(RegraDeNegocioException.class);
        assertThatThrownBy(() -> cadastrar("x".repeat(151), null)).isInstanceOf(RegraDeNegocioException.class);
        assertThat(cadastrar("x".repeat(150), null).nome()).hasSize(150);
    }

    @Test
    @DisplayName("CA-02: o CNPJ repetido é recusado, escrito com ou sem pontuação, no cadastro e na edição")
    void cnpjRepetido() {
        assertThat(cadastrar("Metais Sul", CNPJ).cnpj()).isEqualTo(CNPJ_GRAVADO);
        Fornecedor outro = cadastrar("Aços Brasil", null);

        assertThatThrownBy(() -> cadastrar("Tintas Norte", CNPJ_GRAVADO))
                .isInstanceOf(FornecedorJaCadastradoException.class);
        assertThatThrownBy(() -> editar(outro.id(), "Aços Brasil", CNPJ, 0))
                .isInstanceOf(FornecedorJaCadastradoException.class)
                .hasMessage("Já existe um fornecedor com este CNPJ.");
        assertThat(fornecedores.buscarPorId(outro.id())).contains(outro);
    }

    @Test
    @DisplayName("se o repetido está inativo, a recusa diz isso e como reativar, no nome e no CNPJ")
    void repetidoInativo() {
        situacao.desativar(cadastrar("Metais Sul", CNPJ).id());
        String comoReativar = ", mas ele está inativo. Para usá-lo, reative-o em Cadastros › Fornecedores.";

        assertThatThrownBy(() -> cadastrar("METAIS SUL", null))
                .hasMessage("Já existe um fornecedor com o nome \"Metais Sul\"" + comoReativar);
        assertThatThrownBy(() -> cadastrar("Tintas Norte", CNPJ))
                .hasMessage("Já existe um fornecedor com este CNPJ" + comoReativar);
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
    @DisplayName("CA-07, CA-11: a edição guarda na trilha o nome e o CNPJ de antes e os novos")
    void edita() {
        Fornecedor fornecedor = cadastrar("Metais Sul", CNPJ);

        Fornecedor editado = editar(fornecedor.id(), "Metais do Sul", "11.222.333/0001-81", 0);

        assertThat(editado.versao()).isEqualTo(1);
        assertThat(trilha.eventos(AcaoAuditoria.ALTERADO))
                .singleElement()
                .satisfies(e -> assertThat(e.getDetalhes())
                        .containsEntry("nome", Map.of("de", "Metais Sul", "para", "Metais do Sul"))
                        .containsEntry("cnpj", Map.of("de", CNPJ_GRAVADO, "para", "11222333000181")));
    }

    @Test
    @DisplayName("mudar só a caixa do próprio nome é aceito; o nome de outro fornecedor, não")
    void nomeNaEdicao() {
        Fornecedor fornecedor = cadastrar("metais sul", null);
        cadastrar("Aços Brasil", null);

        assertThat(editar(fornecedor.id(), "Metais Sul", null, 0).nome()).isEqualTo("Metais Sul");
        assertThatThrownBy(() -> editar(fornecedor.id(), "AÇOS BRASIL", null, 1))
                .isInstanceOf(FornecedorJaCadastradoException.class);
    }

    @Test
    @DisplayName("salvar sem mudar nada não soma versão nem gera evento")
    void edicaoSemMudanca() {
        Fornecedor fornecedor = cadastrar("Metais Sul", CNPJ);

        assertThat(editar(fornecedor.id(), " Metais Sul", CNPJ_GRAVADO, 0).versao())
                .isZero();
        assertThat(trilha.eventos(AcaoAuditoria.ALTERADO)).isEmpty();
    }

    @Test
    @DisplayName("CA-08: a edição sobre uma versão antiga é recusada, também quando a mudança foi a desativação")
    void versaoAntiga() {
        Fornecedor fornecedor = cadastrar("Metais Sul", null);
        situacao.desativar(fornecedor.id());

        assertThatThrownBy(() -> editar(fornecedor.id(), "Outro", null, 0))
                .isInstanceOf(EdicaoConcorrenteException.class);
        assertThat(fornecedores.buscarPorId(fornecedor.id()).orElseThrow().nome())
                .isEqualTo("Metais Sul");
    }

    @Test
    @DisplayName("CA-11: desativa e reativa, com um evento para cada; repetir a mesma ação é recusado")
    void situacao() {
        UUID id = cadastrar("Metais Sul", CNPJ).id();

        assertThat(situacao.desativar(id).ativo()).isFalse();
        assertThatThrownBy(() -> situacao.desativar(id))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("já está desativado");
        assertThat(situacao.reativar(id)).returns(true, Fornecedor::ativo).returns(CNPJ_GRAVADO, Fornecedor::cnpj);
        assertThatThrownBy(() -> situacao.reativar(id))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("já está ativo");

        assertThat(trilha.eventos(AcaoAuditoria.STATUS_ALTERADO))
                .extracting(e -> e.getDetalhes().get("status"))
                .containsExactly(Map.of("de", "ATIVO", "para", "INATIVO"), Map.of("de", "INATIVO", "para", "ATIVO"));
    }

    @Test
    @DisplayName("fornecedor inexistente é recusado em todas as ações")
    void inexistente() {
        UUID id = UUID.randomUUID();

        assertThatThrownBy(() -> editar(id, "Metais Sul", null, 0))
                .isInstanceOf(FornecedorNaoEncontradoException.class);
        assertThatThrownBy(() -> situacao.desativar(id)).isInstanceOf(FornecedorNaoEncontradoException.class);
        assertThatThrownBy(() -> new ConsultarFornecedores(fornecedores).porId(id))
                .isInstanceOf(FornecedorNaoEncontradoException.class);
    }

    private Fornecedor cadastrar(String nome, String cnpj) {
        return cadastrar.executar(new CadastrarFornecedor.Comando(nome, cnpj));
    }

    private Fornecedor editar(UUID id, String nome, String cnpj, long versao) {
        return editar.executar(new EditarFornecedor.Comando(id, nome, cnpj, versao));
    }
}
