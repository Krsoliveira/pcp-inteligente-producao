package com.krsoliveira.pcp.application.centro;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.krsoliveira.pcp.application.comum.EdicaoConcorrenteException;
import com.krsoliveira.pcp.application.comum.TrilhaDeAuditoriaEmMemoria;
import com.krsoliveira.pcp.domain.RegraDeNegocioException;
import com.krsoliveira.pcp.domain.auditoria.AcaoAuditoria;
import com.krsoliveira.pcp.domain.centro.CentroDeTrabalho;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Cadastrar, editar, desativar e reativar um centro de trabalho. */
class CadastroDeCentrosTest {

    private final CentroDeTrabalhoRepositoryEmMemoria centros = new CentroDeTrabalhoRepositoryEmMemoria();
    private final TrilhaDeAuditoriaEmMemoria trilha = new TrilhaDeAuditoriaEmMemoria();
    private final CadastrarCentroDeTrabalho cadastrar = new CadastrarCentroDeTrabalho(centros, trilha.execucao());
    private final EditarCentroDeTrabalho editar = new EditarCentroDeTrabalho(centros, trilha.execucao());
    private final SituacaoDoCentroDeTrabalho situacao = new SituacaoDoCentroDeTrabalho(centros, trilha.execucao());

    @Test
    @DisplayName("nasce ativo, na versão 0, sem os espaços em volta e sem descrição quando ela vem em branco")
    void cadastra() {
        CentroDeTrabalho centro = cadastrar(" Corte ", " ");

        assertThat(centros.buscarPorId(centro.id())).contains(centro);
        assertThat(centro.nome()).isEqualTo("Corte");
        assertThat(centro.descricao()).isNull();
        assertThat(centro.ativo()).isTrue();
        assertThat(centro.versao()).isZero();
        assertThat(centro.assinatura().criadoPor()).isEqualTo(TrilhaDeAuditoriaEmMemoria.USUARIO_TESTE);
    }

    @Test
    @DisplayName("CA-01: nome repetido, em branco ou longo demais é recusado, mesmo que o outro esteja desativado")
    void nomeInvalido() {
        situacao.desativar(cadastrar("Montagem", null).id());

        assertThatThrownBy(() -> cadastrar("montagem ", null)).isInstanceOf(NomeDeCentroJaUtilizadoException.class);
        assertThatThrownBy(() -> cadastrar(" ", null)).isInstanceOf(RegraDeNegocioException.class);
        assertThatThrownBy(() -> cadastrar("x".repeat(61), null)).isInstanceOf(RegraDeNegocioException.class);
        assertThatThrownBy(() -> cadastrar("Corte", "x".repeat(201))).isInstanceOf(RegraDeNegocioException.class);
        assertThat(trilha.eventos(AcaoAuditoria.CRIADO)).hasSize(1);
    }

    @Test
    @DisplayName("CA-07, CA-12: a edição guarda na trilha o nome e a descrição de antes e os novos")
    void edita() {
        CentroDeTrabalho centro = cadastrar("Corte", null);

        CentroDeTrabalho editado = editar(centro.id(), "Corte a laser", "Galpão 2", 0);

        assertThat(editado.versao()).isEqualTo(1);
        assertThat(trilha.eventos(AcaoAuditoria.ALTERADO)).singleElement().satisfies(e -> {
            assertThat(e.getDetalhes().get("nome")).isEqualTo(Map.of("de", "Corte", "para", "Corte a laser"));
            assertThat(e.getDetalhes().get("descricao")).asString().contains("Galpão 2");
        });
    }

    @Test
    @DisplayName("mudar só a caixa do próprio nome é aceito; o nome de outro centro, não")
    void nomeNaEdicao() {
        CentroDeTrabalho centro = cadastrar("corte", null);
        cadastrar("Montagem", null);

        assertThat(editar(centro.id(), "Corte", null, 0).nome()).isEqualTo("Corte");
        assertThatThrownBy(() -> editar(centro.id(), "MONTAGEM", null, 1))
                .isInstanceOf(NomeDeCentroJaUtilizadoException.class);
        assertThat(centros.buscarPorId(centro.id()).orElseThrow().nome()).isEqualTo("Corte");
    }

    @Test
    @DisplayName("salvar sem mudar nada não soma versão nem gera evento")
    void edicaoSemMudanca() {
        CentroDeTrabalho centro = cadastrar("Corte", "Galpão 2");

        assertThat(editar(centro.id(), " Corte", "Galpão 2 ", 0).versao()).isZero();
        assertThat(trilha.eventos(AcaoAuditoria.ALTERADO)).isEmpty();
    }

    @Test
    @DisplayName("CA-08: a edição sobre uma versão antiga é recusada, também quando a mudança foi a desativação")
    void versaoAntiga() {
        CentroDeTrabalho centro = cadastrar("Corte", null);
        situacao.desativar(centro.id());

        assertThatThrownBy(() -> editar(centro.id(), "Outro", null, 0)).isInstanceOf(EdicaoConcorrenteException.class);
        assertThat(centros.buscarPorId(centro.id()).orElseThrow().nome()).isEqualTo("Corte");
    }

    @Test
    @DisplayName("CA-12: desativa e reativa, com um evento para cada; repetir a mesma ação é recusado")
    void situacao() {
        UUID id = cadastrar("Corte", null).id();

        assertThat(situacao.desativar(id).ativo()).isFalse();
        assertThatThrownBy(() -> situacao.desativar(id))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("já está desativado");
        assertThat(situacao.reativar(id).ativo()).isTrue();
        assertThatThrownBy(() -> situacao.reativar(id))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("já está ativo");

        assertThat(trilha.eventos(AcaoAuditoria.STATUS_ALTERADO))
                .extracting(e -> e.getDetalhes().get("status"))
                .containsExactly(Map.of("de", "ATIVO", "para", "INATIVO"), Map.of("de", "INATIVO", "para", "ATIVO"));
    }

    @Test
    @DisplayName("centro inexistente é recusado em todas as ações")
    void inexistente() {
        UUID id = UUID.randomUUID();

        assertThatThrownBy(() -> editar(id, "Corte", null, 0))
                .isInstanceOf(CentroDeTrabalhoNaoEncontradoException.class);
        assertThatThrownBy(() -> situacao.desativar(id)).isInstanceOf(CentroDeTrabalhoNaoEncontradoException.class);
        assertThatThrownBy(() -> new ConsultarCentrosDeTrabalho(centros).porId(id))
                .isInstanceOf(CentroDeTrabalhoNaoEncontradoException.class);
    }

    private CentroDeTrabalho cadastrar(String nome, String descricao) {
        return cadastrar.executar(new CadastrarCentroDeTrabalho.Comando(nome, descricao));
    }

    private CentroDeTrabalho editar(UUID id, String nome, String descricao, long versao) {
        return editar.executar(new EditarCentroDeTrabalho.Comando(id, nome, descricao, versao));
    }
}
