package com.krsoliveira.pcp.application.ordem;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.krsoliveira.pcp.domain.RegraDeNegocioException;
import com.krsoliveira.pcp.domain.auditoria.Pagina;
import com.krsoliveira.pcp.domain.comum.PedidoDePagina;
import com.krsoliveira.pcp.domain.ordem.FiltroOrdens;
import com.krsoliveira.pcp.domain.ordem.OrdemProducao;
import com.krsoliveira.pcp.domain.ordem.StatusOrdemProducao;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ConsultarOrdensProducaoTest {

    private OrdemProducaoRepositoryEmMemoria repositorio;
    private ConsultarOrdensProducao casoDeUso;

    @BeforeEach
    void setUp() {
        repositorio = new OrdemProducaoRepositoryEmMemoria();
        casoDeUso = new ConsultarOrdensProducao(repositorio);
        for (int i = 1; i <= 7; i++) {
            repositorio.salvar(ordem("OP-A-00" + i));
        }
        var liberada = ordem("OP-B-001");
        liberada.alterarStatusPara(StatusOrdemProducao.LIBERADA, "teste");
        repositorio.salvar(liberada);
    }

    @Test
    @DisplayName("sem filtro devolve a primeira página e o total de todas as ordens")
    void semFiltro() {
        Pagina<OrdemProducao> pagina = casoDeUso.pesquisar(FiltroOrdens.semFiltro(), PedidoDePagina.de(0, 5));

        assertThat(pagina.itens()).hasSize(5);
        assertThat(pagina.total()).isEqualTo(8);
        assertThat(pagina.totalPaginas()).isEqualTo(2);
    }

    @Test
    @DisplayName("devolve o código de cada ordem pedida e ignora a que não existe")
    void codigosPorId() {
        var conhecida = repositorio.salvar(ordem("OP-C-001"));

        assertThat(casoDeUso.codigosPorId(List.of(conhecida.getId(), UUID.randomUUID())))
                .containsOnly(Map.entry(conhecida.getId(), "OP-C-001"));
        assertThat(casoDeUso.codigosPorId(List.of())).isEmpty();
    }

    @Test
    @DisplayName("a última página traz só o que sobrou")
    void ultimaPagina() {
        Pagina<OrdemProducao> pagina = casoDeUso.pesquisar(FiltroOrdens.semFiltro(), PedidoDePagina.de(1, 5));

        assertThat(pagina.itens()).hasSize(3);
        assertThat(pagina.pagina()).isEqualTo(1);
    }

    @Test
    @DisplayName("página além do fim volta vazia, mas com o total correto")
    void paginaAlemDoFim() {
        Pagina<OrdemProducao> pagina = casoDeUso.pesquisar(FiltroOrdens.semFiltro(), PedidoDePagina.de(99, 5));

        assertThat(pagina.itens()).isEmpty();
        assertThat(pagina.total()).isEqualTo(8);
    }

    @Test
    @DisplayName("as ordens mais recentes vêm primeiro")
    void maisRecentesPrimeiro() {
        Pagina<OrdemProducao> pagina = casoDeUso.pesquisar(FiltroOrdens.semFiltro(), PedidoDePagina.de(0, 3));

        assertThat(pagina.itens())
                .extracting(OrdemProducao::getCodigo)
                .containsExactly("OP-B-001", "OP-A-007", "OP-A-006");
    }

    @Test
    @DisplayName("busca pelo trecho do código, sem diferenciar maiúsculas")
    void buscaPorCodigo() {
        Pagina<OrdemProducao> pagina = casoDeUso.pesquisar(new FiltroOrdens("op-b", null), PedidoDePagina.de(0, 25));

        assertThat(pagina.itens()).extracting(OrdemProducao::getCodigo).containsExactly("OP-B-001");
    }

    @Test
    @DisplayName("filtra por status")
    void filtroPorStatus() {
        Pagina<OrdemProducao> pagina =
                casoDeUso.pesquisar(new FiltroOrdens(null, StatusOrdemProducao.LIBERADA), PedidoDePagina.de(0, 25));

        assertThat(pagina.total()).isEqualTo(1);
    }

    @Test
    @DisplayName("busca e status se combinam")
    void buscaEStatus() {
        Pagina<OrdemProducao> pagina =
                casoDeUso.pesquisar(new FiltroOrdens("OP-A", StatusOrdemProducao.LIBERADA), PedidoDePagina.de(0, 25));

        assertThat(pagina.total()).isZero();
    }

    @Test
    @DisplayName("filtra pelo período do início planejado, com limites inclusivos")
    void filtroPorPeriodo() {
        repositorio.salvar(ordemComInicio("OP-C-001", LocalDate.of(2026, 3, 10)));
        repositorio.salvar(ordemComInicio("OP-C-002", LocalDate.of(2026, 3, 20)));

        var noPeriodo = casoDeUso.pesquisar(
                new FiltroOrdens(null, null, LocalDate.of(2026, 3, 10), LocalDate.of(2026, 3, 20)),
                PedidoDePagina.de(0, 25));
        var soDepois = casoDeUso.pesquisar(
                new FiltroOrdens(null, null, LocalDate.of(2026, 3, 11), null), PedidoDePagina.de(0, 25));
        var soAntes = casoDeUso.pesquisar(
                new FiltroOrdens(null, null, null, LocalDate.of(2026, 3, 10)), PedidoDePagina.de(0, 25));

        assertThat(noPeriodo.itens())
                .extracting(OrdemProducao::getCodigo)
                .containsExactlyInAnyOrder("OP-C-001", "OP-C-002");
        assertThat(soDepois.itens()).extracting(OrdemProducao::getCodigo).containsExactly("OP-C-002");
        assertThat(soAntes.total()).isEqualTo(8 + 1); // as 8 de janeiro e a de 10/03
    }

    @Test
    @DisplayName("período, busca e status se combinam")
    void periodoBuscaEStatus() {
        var liberada = ordemComInicio("OP-D-001", LocalDate.of(2026, 5, 5));
        liberada.alterarStatusPara(StatusOrdemProducao.LIBERADA, "teste");
        repositorio.salvar(liberada);
        repositorio.salvar(ordemComInicio("OP-D-002", LocalDate.of(2026, 5, 5)));

        var pagina = casoDeUso.pesquisar(
                new FiltroOrdens(
                        "OP-D", StatusOrdemProducao.LIBERADA, LocalDate.of(2026, 5, 1), LocalDate.of(2026, 5, 31)),
                PedidoDePagina.de(0, 25));

        assertThat(pagina.itens()).extracting(OrdemProducao::getCodigo).containsExactly("OP-D-001");
    }

    @Test
    @DisplayName("atrasadas: só as abertas depois do fim planejado; no próprio dia do fim ainda não está atrasada")
    void filtroPorAtrasadas() {
        var cancelada = ordem("OP-E-001");
        cancelada.alterarStatusPara(StatusOrdemProducao.CANCELADA, "teste");
        repositorio.salvar(cancelada);
        LocalDate fim = LocalDate.of(2026, 1, 10); // fim planejado das ordens do cenário

        var noDiaDoFim = casoDeUso.pesquisar(new FiltroOrdens(null, null, null, null, fim), PedidoDePagina.de(0, 25));
        var umDiaDepois = casoDeUso.pesquisar(
                new FiltroOrdens(null, null, null, null, fim.plusDays(1)), PedidoDePagina.de(0, 25));

        assertThat(noDiaDoFim.total()).isZero();
        assertThat(umDiaDepois.total()).isEqualTo(8); // as 8 abertas; a cancelada não conta
        assertThat(umDiaDepois.itens()).extracting(OrdemProducao::getCodigo).doesNotContain("OP-E-001");
    }

    @Test
    @DisplayName(
            "centro de trabalho (nome exato) e fim planejado entram no filtro; período do fim invertido é recusado")
    void filtroPorCentroEFim() {
        repositorio.salvar(OrdemProducao.criar(
                "OP-F-001",
                UUID.randomUUID(),
                UUID.randomUUID(),
                null,
                "Soldagem",
                10,
                LocalDate.of(2026, 6, 1),
                LocalDate.of(2026, 6, 20),
                "teste"));

        var soldagem = casoDeUso.pesquisar(
                new FiltroOrdens(null, null, null, null, null, "Soldagem", null, null), PedidoDePagina.de(0, 25));
        var minusculas = casoDeUso.pesquisar(
                new FiltroOrdens(null, null, null, null, null, "soldagem", null, null), PedidoDePagina.de(0, 25));
        var emJunho = casoDeUso.pesquisar(
                new FiltroOrdens(
                        null, null, null, null, null, null, LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 30)),
                PedidoDePagina.de(0, 25));
        var emJaneiro = casoDeUso.pesquisar(
                new FiltroOrdens(
                        null, null, null, null, null, null, LocalDate.of(2026, 1, 10), LocalDate.of(2026, 1, 10)),
                PedidoDePagina.de(0, 25));

        assertThat(soldagem.itens()).extracting(OrdemProducao::getCodigo).containsExactly("OP-F-001");
        assertThat(minusculas.total()).isZero();
        assertThat(emJunho.itens()).extracting(OrdemProducao::getCodigo).containsExactly("OP-F-001");
        assertThat(emJaneiro.total()).isEqualTo(8); // as 8 ordens do cenário terminam em 10/01
        assertThatThrownBy(() -> new FiltroOrdens(
                        null, null, null, null, null, null, LocalDate.of(2026, 7, 1), LocalDate.of(2026, 6, 1)))
                .isInstanceOf(RegraDeNegocioException.class);
    }

    private static OrdemProducao ordemComInicio(String codigo, LocalDate inicio) {
        return OrdemProducao.criar(
                codigo,
                UUID.randomUUID(),
                UUID.randomUUID(),
                null,
                "Usinagem",
                10,
                inicio,
                inicio.plusDays(5),
                "teste");
    }

    private static OrdemProducao ordem(String codigo) {
        return OrdemProducao.criar(
                codigo,
                UUID.randomUUID(),
                UUID.randomUUID(),
                null,
                "Usinagem",
                10,
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 1, 10),
                "teste");
    }
}
