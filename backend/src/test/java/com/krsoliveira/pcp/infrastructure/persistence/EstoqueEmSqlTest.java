package com.krsoliveira.pcp.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.krsoliveira.pcp.BancoDeTesteIsolado;
import com.krsoliveira.pcp.application.estoque.ConsultarEstoque;
import com.krsoliveira.pcp.application.estoque.ConsultarEstoque.ItemEstoque;
import com.krsoliveira.pcp.domain.auditoria.Pagina;
import com.krsoliveira.pcp.domain.comum.PedidoDePagina;
import com.krsoliveira.pcp.domain.estoque.FiltroEstoque;
import com.krsoliveira.pcp.domain.estoque.ResumoEstoque;
import com.krsoliveira.pcp.domain.material.FiltroMateriais;
import com.krsoliveira.pcp.domain.material.Material;
import com.krsoliveira.pcp.domain.material.TipoMaterial;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Pesquisa e alertas do estoque, feitos no banco, com PostgreSQL real. A regra de referência está aqui, escrita em Java
 * sobre a posição de todos os materiais: as duas contas têm de dar o mesmo resultado, na mesma ordem.
 */
@SpringBootTest
@BancoDeTesteIsolado
class EstoqueEmSqlTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 10, 3);
    private static final int DIAS_DE_ALERTA = 30;
    private static final PedidoDePagina PRIMEIRA = PedidoDePagina.de(0, 25);

    @Autowired
    private ConsultarEstoque estoque;

    @Autowired
    private JdbcTemplate jdbc;

    private final UUID nota = UUID.randomUUID();

    @BeforeEach
    void limpar() {
        List.of("lote", "nota_fiscal_entrada", "material").forEach(tabela -> jdbc.update("DELETE FROM " + tabela));
        jdbc.update("INSERT INTO fornecedor (id, nome, criado_em, atualizado_em, criado_por, atualizado_por) "
                + "VALUES (gen_random_uuid(), 'F', now(), now(), 't', 't') ON CONFLICT (nome) DO NOTHING");
        jdbc.update(
                "INSERT INTO nota_fiscal_entrada VALUES (?, 'F', 'NF', DATE '2026-01-01', DATE '2026-01-01', now(), now(), 't', 't')",
                nota);
    }

    @Test
    @DisplayName(
            "com 130 materiais e todas as combinações de filtro, o banco e a regra dão as mesmas páginas e alertas")
    void igualARegraDeReferencia() {
        massaVariada();
        List<ItemEstoque> todos = estoque.executar(HOJE);
        assertThat(todos).hasSize(130);

        for (String busca :
                new String[] {null, "MATERIAL 1", "aço", "AÇO", "100%", "_", "110.000.0", "03000001", "nada disso"}) {
            for (TipoMaterial tipo :
                    new TipoMaterial[] {null, TipoMaterial.MATERIA_PRIMA, TipoMaterial.PRODUTO_ACABADO}) {
                for (int opcoes = 0; opcoes < 4; opcoes++) {
                    var filtro =
                            new FiltroEstoque(new FiltroMateriais(busca, tipo), (opcoes & 1) == 1, (opcoes & 2) == 2);
                    List<ItemEstoque> esperados = pelaRegra(todos, filtro);
                    List<ItemEstoque> obtidos = todasAsPaginas(filtro, esperados.size());

                    assertThat(obtidos)
                            .as("%s", filtro)
                            .usingRecursiveComparison()
                            .isEqualTo(esperados);
                }
            }
        }
        assertThat(estoque.resumo(HOJE)).isEqualTo(resumoPelaRegra(todos));
    }

    @Test
    @DisplayName(
            "entrada mais recente primeiro; empate e quem nunca teve entrada, por código; página além do fim vem vazia")
    void ordemEPaginas() {
        UUID antigo = material("110000001", "Antigo", null);
        UUID recenteB = material("110000003", "Recente B", null);
        UUID recenteA = material("110000002", "Recente A", null);
        material("110000005", "Sem entrada B", null);
        material("103000009", "Sem entrada A", null);
        lote(antigo, 10, "DISPONIVEL", 5, 9);
        lote(recenteB, 10, "DISPONIVEL", 5, 1);
        lote(recenteA, 0, "BLOQUEADO", 5, 1);

        assertThat(descricoes(FiltroEstoque.semFiltro(), PRIMEIRA))
                .containsExactly("Recente A", "Recente B", "Antigo", "Sem entrada A", "Sem entrada B");
        assertThat(descricoes(FiltroEstoque.semFiltro(), PedidoDePagina.de(1, 2)))
                .containsExactly("Antigo", "Sem entrada A");
        for (int pagina : new int[] {3, Integer.MAX_VALUE}) {
            Pagina<ItemEstoque> alem = estoque.pesquisar(FiltroEstoque.semFiltro(), PedidoDePagina.de(pagina, 2), HOJE);
            assertThat(alem.itens()).isEmpty();
            assertThat(alem.total()).isEqualTo(5);
        }
    }

    @Test
    @DisplayName(
            "limites: vence hoje conta como saldo; o 30º dia entra no alerta e o 31º não; saldo igual ao mínimo não está abaixo")
    void limites() {
        lote(material("110000001", "Vence hoje", "10"), 10, "DISPONIVEL", 0, 1);
        lote(material("110000002", "Venceu ontem", "10"), 10, "DISPONIVEL", -1, 1);
        lote(material("110000003", "Trinta dias", "10.0001"), 10, "DISPONIVEL", 30, 1);
        lote(material("110000004", "Trinta e um", null), 10, "DISPONIVEL", 31, 1);
        lote(material("110000005", "Bloqueado", "1"), 10, "BLOQUEADO", 5, 1);
        material("103000001", "Produto sem lote", "1");

        assertThat(estoque.resumo(HOJE)).isEqualTo(new ResumoEstoque(6, 2, 2, 4));
        assertThat(descricoes(new FiltroEstoque(FiltroMateriais.semFiltro(), true, false), PRIMEIRA))
                .containsExactly("Vence hoje", "Trinta dias", "Trinta e um");
        assertThat(descricoes(new FiltroEstoque(FiltroMateriais.semFiltro(), false, true), PRIMEIRA))
                .containsExactly("Venceu ontem", "Trinta dias", "Bloqueado", "Produto sem lote");
    }

    @Test
    @DisplayName("sem nenhum material, a página vem vazia e os alertas zerados")
    void vazio() {
        assertThat(estoque.pesquisar(FiltroEstoque.semFiltro(), PRIMEIRA, HOJE).total())
                .isZero();
        assertThat(estoque.resumo(HOJE)).isEqualTo(new ResumoEstoque(0, 0, 0, 0));
    }

    // ------------------------------------------------------------------ regra de referência

    private static List<ItemEstoque> pelaRegra(List<ItemEstoque> todos, FiltroEstoque filtro) {
        return todos.stream()
                .filter(i -> atende(i.material(), filtro.material()))
                .filter(i -> !filtro.somenteComSaldo()
                        || i.posicao().saldoDisponivel().signum() > 0)
                .filter(i -> !filtro.abaixoDoMinimo() || i.abaixoDoMinimo())
                .sorted(Comparator.comparing(
                                (ItemEstoque i) -> i.posicao().ultimaEntrada(),
                                Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(i -> i.material().getCodigo()))
                .toList();
    }

    private static boolean atende(Material material, FiltroMateriais filtro) {
        String digitos = filtro.digitosDoCodigo();
        return (filtro.tipo() == null || material.getTipo() == filtro.tipo())
                && (filtro.busca() == null
                        || material.getDescricao()
                                .toLowerCase()
                                .contains(filtro.busca().toLowerCase())
                        || (digitos != null && material.getCodigo().contains(digitos)));
    }

    private static ResumoEstoque resumoPelaRegra(List<ItemEstoque> todos) {
        LocalDate limite = HOJE.plusDays(DIAS_DE_ALERTA);
        return new ResumoEstoque(
                todos.size(),
                todos.stream()
                        .map(i -> i.posicao().proximoVencimento())
                        .filter(v -> v != null && !v.isAfter(limite))
                        .count(),
                todos.stream()
                        .filter(i -> i.material().getTipo() == TipoMaterial.MATERIA_PRIMA
                                && i.posicao().saldoDisponivel().signum() <= 0)
                        .count(),
                todos.stream().filter(ItemEstoque::abaixoDoMinimo).count());
    }

    // ------------------------------------------------------------------ apoio

    private List<ItemEstoque> todasAsPaginas(FiltroEstoque filtro, int totalEsperado) {
        List<ItemEstoque> itens = new ArrayList<>();
        Pagina<ItemEstoque> pagina;
        int numero = 0;
        do {
            pagina = estoque.pesquisar(filtro, PedidoDePagina.de(numero++, 50), HOJE);
            assertThat(pagina.total()).as("%s", filtro).isEqualTo(totalEsperado);
            itens.addAll(pagina.itens());
        } while (numero < pagina.totalPaginas());
        return itens;
    }

    private List<String> descricoes(FiltroEstoque filtro, PedidoDePagina pedido) {
        return estoque.pesquisar(filtro, pedido, HOJE).itens().stream()
                .map(i -> i.material().getDescricao())
                .toList();
    }

    /** Sorteio com semente fixa, só entre valores de fronteira: a massa é sempre a mesma. */
    private void massaVariada() {
        Random sorteio = new Random(236);
        String[] prefixos = {"110", "103", "105"};
        String[] nomes = {"Material ", "Aço ", "AÇO 100% ", "Chapa_"};
        String[] minimos = {null, null, "10", "10.0001", "20"};
        String[] status = {"DISPONIVEL", "DISPONIVEL", "DISPONIVEL", "BLOQUEADO", "VENCIDO", "CONSUMIDO"};
        int[] validades = {-1, 0, 1, 30, 31, 200};
        for (int n = 1; n <= 130; n++) {
            UUID id = material(
                    prefixos[n % 3] + "%06d".formatted(n), nomes[sorteio.nextInt(4)] + n, minimos[sorteio.nextInt(5)]);
            for (int lotes = sorteio.nextInt(5); lotes > 0; lotes--) {
                lote(
                        id,
                        sorteio.nextInt(3) * 5,
                        status[sorteio.nextInt(6)],
                        validades[sorteio.nextInt(6)],
                        sorteio.nextInt(12));
            }
        }
    }

    private UUID material(String codigo, String descricao, String minimo) {
        String tipo = switch (codigo.substring(0, 3)) {
            case "103" -> "PRODUTO_ACABADO";
            case "105" -> "SEMIACABADO";
            default -> "MATERIA_PRIMA";
        };
        UUID id = UUID.randomUUID();
        jdbc.update(
                "INSERT INTO material (id, codigo, descricao, tipo, unidade_de_medida, criado_em, atualizado_em, criado_por, atualizado_por, estoque_minimo) "
                        + "VALUES (?, ?, ?, ?, 'KG', now(), now(), 't', 't', ?)",
                id,
                codigo,
                descricao,
                tipo,
                minimo == null ? null : new BigDecimal(minimo));
        return id;
    }

    private void lote(UUID material, int saldo, String status, int diasParaVencer, int diasDesdeAEntrada) {
        jdbc.update(
                "INSERT INTO lote (id, numero_lote, material_id, quantidade, saldo, unidade_de_medida, data_fabricacao, data_validade, "
                        + "status, criado_em, atualizado_em, criado_por, atualizado_por, fornecedor, nota_fiscal, data_emissao_nf, "
                        + "data_recebimento, nota_fiscal_entrada_id) "
                        + "VALUES (?, ?, ?, 100, ?, 'KG', DATE '2026-01-01', ?, ?, TIMESTAMPTZ '2026-10-03 10:00Z' - make_interval(days => ?), "
                        + "now(), 't', 't', 'F', 'NF', DATE '2026-01-01', DATE '2026-01-01', ?)",
                UUID.randomUUID(),
                UUID.randomUUID().toString().substring(0, 18).toUpperCase(),
                material,
                saldo,
                HOJE.plusDays(diasParaVencer),
                status,
                diasDesdeAEntrada,
                nota);
    }
}
