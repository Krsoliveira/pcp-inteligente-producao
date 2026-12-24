package com.krsoliveira.pcp.application.estoque;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.krsoliveira.pcp.application.material.MaterialNaoEncontradoException;
import com.krsoliveira.pcp.application.material.MaterialRepositoryEmMemoria;
import com.krsoliveira.pcp.domain.auditoria.Pagina;
import com.krsoliveira.pcp.domain.comum.PedidoDePagina;
import com.krsoliveira.pcp.domain.estoque.ConsultaEstoque;
import com.krsoliveira.pcp.domain.estoque.FiltroEstoque;
import com.krsoliveira.pcp.domain.estoque.PosicaoEstoque;
import com.krsoliveira.pcp.domain.estoque.ResumoEstoque;
import com.krsoliveira.pcp.domain.material.FiltroMateriais;
import com.krsoliveira.pcp.domain.material.Material;
import com.krsoliveira.pcp.domain.material.TipoMaterial;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ConsultarEstoqueTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 10, 3);
    private static final FiltroEstoque FILTRO = new FiltroEstoque(new FiltroMateriais("aço", null), true, false);

    /** Posições já calculadas: a conta, o filtro e a ordem são do banco e estão em EstoqueEmSqlTest. */
    private record PosicoesProntas(List<PosicaoEstoque> todas) implements ConsultaEstoque {

        @Override
        public List<PosicaoEstoque> posicoes(LocalDate hoje) {
            assertThat(hoje).isEqualTo(HOJE);
            return todas;
        }

        @Override
        public PosicaoEstoque posicaoDe(UUID materialId, LocalDate hoje) {
            return posicoes(hoje).stream()
                    .filter(p -> p.materialId().equals(materialId))
                    .findFirst()
                    .orElseGet(() -> PosicaoEstoque.vazia(materialId));
        }

        @Override
        public Pagina<PosicaoEstoque> pesquisar(FiltroEstoque filtro, PedidoDePagina pedido, LocalDate hoje) {
            assertThat(filtro).isEqualTo(FILTRO);
            return new Pagina<>(posicoes(hoje), pedido.pagina(), pedido.tamanho(), 42);
        }

        @Override
        public ResumoEstoque resumo(LocalDate hoje, LocalDate limiteDeVencimento) {
            assertThat(limiteDeVencimento).isEqualTo(hoje.plusDays(30));
            return new ResumoEstoque(posicoes(hoje).size(), 1, 2, 3);
        }
    }

    @Test
    @DisplayName("lista todos os materiais por código; sem lote, a posição vem zerada")
    void todosOsMateriaisPorCodigo() {
        var materiais = new MaterialRepositoryEmMemoria();
        Material aco = Material.criar("110000001", "Aço", TipoMaterial.MATERIA_PRIMA, "kg", "t");
        Material viga = Material.criar("103000001", "Viga", TipoMaterial.PRODUTO_ACABADO, "un", "t");
        materiais.salvar(aco);
        materiais.salvar(viga);
        var posicaoAco =
                new PosicaoEstoque(aco.getId(), new BigDecimal("120"), 2, BigDecimal.ONE, HOJE.plusDays(30), null, 2);

        var estoque = new ConsultarEstoque(new PosicoesProntas(List.of(posicaoAco)), materiais).executar(HOJE);

        assertThat(estoque).extracting(i -> i.material().getCodigo()).containsExactly("103000001", "110000001");
        assertThat(estoque.get(0).posicao()).isEqualTo(PosicaoEstoque.vazia(viga.getId()));
        assertThat(estoque.get(1).posicao()).isEqualTo(posicaoAco);
    }

    // ------------------------------------------------------------------ pesquisa e resumo

    private final MaterialRepositoryEmMemoria materiais = new MaterialRepositoryEmMemoria();
    private Material aco;
    private Material cobre;
    private Material zinco;
    private Material viga;

    /** Aço (entrada mais recente, vence em 10 dias), Cobre (entrada antiga, sem saldo), Zinco e Viga sem entrada. */
    private ConsultarEstoque estoqueDeExemplo() {
        aco = Material.criar("110000001", "Aço inox", TipoMaterial.MATERIA_PRIMA, "kg", "t");
        cobre = Material.criar("110000002", "Cobre", TipoMaterial.MATERIA_PRIMA, "kg", "t");
        zinco = Material.criar("110000003", "Zinco", TipoMaterial.MATERIA_PRIMA, "kg", "t");
        viga = Material.criar("103000001", "Viga", TipoMaterial.PRODUTO_ACABADO, "un", "t");
        List.of(aco, cobre, zinco, viga).forEach(materiais::salvar);
        var posicoes = List.of(
                new PosicaoEstoque(
                        aco.getId(),
                        new BigDecimal("50"),
                        1,
                        BigDecimal.ZERO,
                        HOJE.plusDays(10),
                        Instant.parse("2026-10-02T10:00:00Z"),
                        1),
                new PosicaoEstoque(
                        cobre.getId(),
                        BigDecimal.ZERO,
                        0,
                        new BigDecimal("5"),
                        null,
                        Instant.parse("2026-09-01T10:00:00Z"),
                        1));
        return new ConsultarEstoque(new PosicoesProntas(posicoes), materiais);
    }

    @Test
    @DisplayName("um material só: a mesma posição da lista; sem lote vem zerada; inexistente é recusado")
    void umMaterial() {
        var consulta = estoqueDeExemplo();

        assertThat(consulta.porMaterial(aco.getId(), HOJE))
                .isEqualTo(consulta.executar(HOJE).stream()
                        .filter(i -> i.material().equals(aco))
                        .findFirst()
                        .orElseThrow());
        assertThat(consulta.porMaterial(viga.getId(), HOJE).posicao()).isEqualTo(PosicaoEstoque.vazia(viga.getId()));
        assertThatThrownBy(() -> consulta.porMaterial(UUID.randomUUID(), HOJE))
                .isInstanceOf(MaterialNaoEncontradoException.class);
    }

    @Test
    @DisplayName("pesquisa: junta o material a cada posição, na ordem e com o total que o banco devolveu")
    void pesquisaJuntaOMaterial() {
        var pagina = estoqueDeExemplo().pesquisar(FILTRO, PedidoDePagina.de(2, 25), HOJE);

        assertThat(pagina.itens()).extracting(i -> i.material().getCodigo()).containsExactly("110000001", "110000002");
        assertThat(pagina.itens())
                .allSatisfy(i -> assertThat(i.posicao().materialId())
                        .isEqualTo(i.material().getId()));
        assertThat(pagina)
                .extracting(Pagina::pagina, Pagina::tamanho, Pagina::total)
                .containsExactly(2, 25, 42L);
    }

    @Test
    @DisplayName("resumo: o alerta de vencimento vai até o 30º dia")
    void resumoDosAlertas() {
        assertThat(estoqueDeExemplo().resumo(HOJE)).isEqualTo(new ResumoEstoque(2, 1, 2, 3));
    }
}
