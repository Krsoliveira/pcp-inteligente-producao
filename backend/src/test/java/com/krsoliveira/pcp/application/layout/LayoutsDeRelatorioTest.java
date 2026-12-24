package com.krsoliveira.pcp.application.layout;

import static com.krsoliveira.pcp.domain.layout.RelatorioExportavel.CONSUMO_DE_ORDENS;
import static com.krsoliveira.pcp.domain.layout.RelatorioExportavel.ESTOQUE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.krsoliveira.pcp.application.auth.UsuarioRepositoryEmMemoria;
import com.krsoliveira.pcp.application.comum.EdicaoConcorrenteException;
import com.krsoliveira.pcp.application.comum.Transacao;
import com.krsoliveira.pcp.domain.RegraDeNegocioException;
import com.krsoliveira.pcp.domain.acesso.AcessoNegadoException;
import com.krsoliveira.pcp.domain.acesso.Permissao;
import com.krsoliveira.pcp.domain.layout.LayoutDeRelatorio;
import com.krsoliveira.pcp.domain.layout.LayoutDeRelatorioRepository;
import com.krsoliveira.pcp.domain.layout.OrientacaoDaPagina;
import com.krsoliveira.pcp.domain.layout.RelatorioExportavel;
import com.krsoliveira.pcp.domain.usuario.Usuario;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Os quatro casos de uso dos layouts, com repositórios em memória. */
class LayoutsDeRelatorioTest {

    private final UsuarioRepositoryEmMemoria usuarios = new UsuarioRepositoryEmMemoria();
    private final LayoutsEmMemoria repositorio = new LayoutsEmMemoria();
    private String logado = "ana@pcp.com";
    private Set<Permissao> permissoes =
            EnumSet.of(Permissao.ESTOQUE_VISUALIZAR, Permissao.RELATORIO_CONSUMO_VISUALIZAR);

    private final DonoDosLayouts dono = new DonoDosLayouts(() -> logado, usuarios, () -> permissoes);
    private final ConsultarLayouts consultar = new ConsultarLayouts(repositorio, dono);
    private final CriarLayout criar = new CriarLayout(repositorio, dono, Transacao.direta());
    private final AlterarLayout alterar = new AlterarLayout(repositorio, dono, Transacao.direta());
    private final ExcluirLayout excluir = new ExcluirLayout(repositorio, dono, Transacao.direta());

    @BeforeEach
    void cadastrarPessoas() {
        for (String email : List.of("ana@pcp.com", "bia@pcp.com")) {
            usuarios.salvar(Usuario.criar("Pessoa", email, "hash", UUID.randomUUID()));
        }
    }

    @Test
    @DisplayName(
            "CA-08: nome repetido é recusado sem diferenciar maiúsculas; em outro relatório ou de outra pessoa, vale")
    void nomeRepetido() {
        criar(ESTOQUE, "Semanal");
        assertThatThrownBy(() -> criar(ESTOQUE, " semanal")).isInstanceOf(NomeDeLayoutJaUtilizadoException.class);
        criar(CONSUMO_DE_ORDENS, "Semanal");
        logado = "bia@pcp.com";
        criar(ESTOQUE, "Semanal");
        assertThat(repositorio.layouts).hasSize(3);
    }

    @Test
    @DisplayName("CA-08: alterar aceita manter ou mudar a caixa do próprio nome, mas não usar o de outro layout")
    void nomeNaAlteracao() {
        LayoutDeRelatorio semanal = criar(ESTOQUE, "Semanal");
        criar(ESTOQUE, "Mensal");

        assertThat(alterar(semanal, "SEMANAL", 0))
                .extracting(LayoutDeRelatorio::nome, LayoutDeRelatorio::versao)
                .containsExactly("SEMANAL", 1L);
        assertThatThrownBy(() -> alterar(semanal, "mensal", 1)).isInstanceOf(NomeDeLayoutJaUtilizadoException.class);
    }

    @Test
    @DisplayName("CA-09: o 21º layout do relatório é recusado; excluir um abre a vaga")
    void limite() {
        for (int i = 0; i < 20; i++) {
            criar(ESTOQUE, "Layout " + i);
        }
        assertThatThrownBy(() -> criar(ESTOQUE, "Mais um"))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("Exclua algum");
        criar(CONSUMO_DE_ORDENS, "Mais um");

        excluir.executar(consultar.executar(ESTOQUE).getFirst().id());
        assertThat(criar(ESTOQUE, "Mais um").nome()).isEqualTo("Mais um");
    }

    @Test
    @DisplayName("CA-10: o layout de outra pessoa não aparece, não muda e não se exclui")
    void deOutraPessoa() {
        LayoutDeRelatorio daAna = criar(ESTOQUE, "Semanal");
        logado = "bia@pcp.com";

        assertThat(consultar.executar(ESTOQUE)).isEmpty();
        assertThatThrownBy(() -> alterar(daAna, "Meu", 0)).isInstanceOf(LayoutNaoEncontradoException.class);
        assertThatThrownBy(() -> excluir.executar(daAna.id())).isInstanceOf(LayoutNaoEncontradoException.class);
        assertThat(repositorio.layouts).containsExactly(daAna);
    }

    @Test
    @DisplayName("CA-11: sem a permissão do relatório, nenhuma operação sobre os layouts dele")
    void semPermissao() {
        LayoutDeRelatorio doConsumo = criar(CONSUMO_DE_ORDENS, "Semanal");
        permissoes = EnumSet.of(Permissao.ESTOQUE_VISUALIZAR);

        assertThatThrownBy(() -> consultar.executar(CONSUMO_DE_ORDENS)).isInstanceOf(AcessoNegadoException.class);
        assertThatThrownBy(() -> criar(CONSUMO_DE_ORDENS, "Outro")).isInstanceOf(AcessoNegadoException.class);
        assertThatThrownBy(() -> alterar(doConsumo, "Outro", 0)).isInstanceOf(AcessoNegadoException.class);
        assertThatThrownBy(() -> excluir.executar(doConsumo.id())).isInstanceOf(AcessoNegadoException.class);
        assertThat(repositorio.layouts).containsExactly(doConsumo);
    }

    @Test
    @DisplayName("CA-13: a edição sobre versão antiga é recusada e a primeira fica")
    void versaoAntiga() {
        LayoutDeRelatorio layout = criar(ESTOQUE, "Semanal");
        alterar(layout, "Primeira", 0);

        assertThatThrownBy(() -> alterar(layout, "Segunda", 0)).isInstanceOf(EdicaoConcorrenteException.class);
        assertThat(consultar.executar(ESTOQUE))
                .extracting(LayoutDeRelatorio::nome)
                .containsExactly("Primeira");
    }

    private LayoutDeRelatorio criar(RelatorioExportavel relatorio, String nome) {
        return criar.executar(new CriarLayout.Comando(relatorio, nome, List.of("codigo"), OrientacaoDaPagina.PAISAGEM));
    }

    private LayoutDeRelatorio alterar(LayoutDeRelatorio layout, String nome, long versao) {
        return alterar.executar(
                new AlterarLayout.Comando(layout.id(), nome, List.of("codigo"), OrientacaoDaPagina.RETRATO, versao));
    }

    private static class LayoutsEmMemoria implements LayoutDeRelatorioRepository {

        private final List<LayoutDeRelatorio> layouts = new ArrayList<>();

        @Override
        public List<LayoutDeRelatorio> listar(UUID usuarioId, RelatorioExportavel relatorio) {
            return layouts.stream()
                    .filter(l -> l.usuarioId().equals(usuarioId) && l.relatorio() == relatorio)
                    .toList();
        }

        @Override
        public Optional<LayoutDeRelatorio> buscar(UUID id, UUID usuarioId) {
            return layouts.stream()
                    .filter(l -> l.id().equals(id) && l.usuarioId().equals(usuarioId))
                    .findFirst();
        }

        @Override
        public void salvar(LayoutDeRelatorio layout) {
            layouts.removeIf(l -> l.id().equals(layout.id()));
            layouts.add(layout);
        }

        @Override
        public void excluir(LayoutDeRelatorio layout) {
            layouts.removeIf(l -> l.id().equals(layout.id()));
        }
    }
}
