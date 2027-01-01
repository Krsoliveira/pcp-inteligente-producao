package com.krsoliveira.pcp.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.krsoliveira.pcp.BancoDeTesteIsolado;
import com.krsoliveira.pcp.application.fornecedor.CadastrarFornecedor;
import com.krsoliveira.pcp.application.fornecedor.ConsultarFornecedores;
import com.krsoliveira.pcp.application.fornecedor.EditarFornecedor;
import com.krsoliveira.pcp.application.fornecedor.FornecedorJaCadastradoException;
import com.krsoliveira.pcp.application.fornecedor.SituacaoDoFornecedor;
import com.krsoliveira.pcp.application.notafiscal.NotaFiscalDuplicadaException;
import com.krsoliveira.pcp.application.notafiscal.RegistrarEntradaNotaFiscal;
import com.krsoliveira.pcp.domain.comum.PedidoDePagina;
import com.krsoliveira.pcp.domain.fornecedor.FiltroFornecedores;
import com.krsoliveira.pcp.domain.fornecedor.Fornecedor;
import com.krsoliveira.pcp.domain.lote.Lote;
import com.krsoliveira.pcp.domain.lote.LoteRepository;
import com.krsoliveira.pcp.domain.material.Material;
import com.krsoliveira.pcp.domain.material.MaterialRepository;
import com.krsoliveira.pcp.domain.material.TipoMaterial;
import com.krsoliveira.pcp.domain.notafiscal.NotaFiscalEntradaRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/** O que só o PostgreSQL real prova no cadastro de fornecedores: pesquisa, troca de nome em cascata e concorrência. */
@SpringBootTest
@BancoDeTesteIsolado
class FornecedoresNoBancoTest {

    private static final int REPETICOES = 5;
    private static final LocalDate DIA = LocalDate.of(2026, 8, 1);

    @Autowired
    private CadastrarFornecedor cadastrar;

    @Autowired
    private EditarFornecedor editar;

    @Autowired
    private SituacaoDoFornecedor situacao;

    @Autowired
    private ConsultarFornecedores consultar;

    @Autowired
    private RegistrarEntradaNotaFiscal lancarNota;

    @Autowired
    private MaterialRepository materiais;

    @Autowired
    private LoteRepository lotes;

    @Autowired
    private NotaFiscalEntradaRepository notas;

    @Test
    @DisplayName("pesquisa por trecho do nome ou do CNPJ, com ou sem pontuação, e por situação, em ordem alfabética")
    void pesquisa() {
        cadastrar("Pesquisa Zinco 100%", null);
        cadastrar("Pesquisa Aço", "12.ABC.345/01DE-35");
        situacao.desativar(cadastrar("Pesquisa Tinta", null).id());

        assertThat(nomes("pesquisa", null)).containsExactly("Pesquisa Aço", "Pesquisa Tinta", "Pesquisa Zinco 100%");
        assertThat(nomes("PESQUISA", true)).containsExactly("Pesquisa Aço", "Pesquisa Zinco 100%");
        assertThat(nomes("pesquisa", false)).containsExactly("Pesquisa Tinta");
        assertThat(nomes("12.abc.345", null)).containsExactly("Pesquisa Aço");
        assertThat(nomes("100%", null)).containsExactly("Pesquisa Zinco 100%");
        assertThat(nomes("./-", null)).isEmpty();
    }

    @Test
    @DisplayName("CA-07: trocar o nome muda a nota e o lote antigos, e a mesma nota continua recusada como repetida")
    void trocaDeNome() {
        Fornecedor fornecedor = cadastrar("Antes", null);
        var entrada = lancar("Antes", "NF-1", "L-1");

        editar.executar(new EditarFornecedor.Comando(fornecedor.id(), "Depois", null, 0));

        assertThat(notas.buscarPorId(entrada.nota().getId()).orElseThrow().getFornecedor())
                .isEqualTo("Depois");
        assertThat(fornecedorDoLote(entrada)).isEqualTo("Depois");
        assertThatThrownBy(() -> lancar("Depois", "NF-1", "L-2")).isInstanceOf(NotaFiscalDuplicadaException.class);
    }

    @Test
    @DisplayName("gravar um lote lido antes da troca de nome não falha nem traz o nome antigo de volta")
    void loteLidoAntesDaTroca() {
        Fornecedor fornecedor = cadastrar("Lido antes", null);
        var entrada = lancar("Lido antes", "NF-2", "L-3");
        Lote lidoAntes = lotes.buscarPorId(entrada.lotes().get(0).getId()).orElseThrow();
        editar.executar(new EditarFornecedor.Comando(fornecedor.id(), "Trocado", null, 0));

        lotes.salvar(lidoAntes);

        assertThat(fornecedorDoLote(entrada)).isEqualTo("Trocado");
    }

    @Test
    @DisplayName("dois cadastros simultâneos com o mesmo nome, ou com o mesmo CNPJ, não passam juntos")
    void cadastrosSimultaneos() throws Exception {
        String cnpj = "11222333000181";
        for (int i = 0; i < REPETICOES; i++) {
            String nome = "Simultâneo " + i;
            assertThat(emParalelo(() -> cadastrar(nome, null), () -> cadastrar(nome.toUpperCase(), null)))
                    .isEqualTo(1);
        }
        assertThat(emParalelo(() -> cadastrar("CNPJ um", cnpj), () -> cadastrar("CNPJ dois", cnpj)))
                .isEqualTo(1);
    }

    /** Quantos passaram; quem não passou tem de ter sido recusado como repetido. */
    private static int emParalelo(Callable<Fornecedor> primeiro, Callable<Fornecedor> segundo) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            int aceitos = 0;
            for (Future<Fornecedor> futuro : pool.invokeAll(List.of(primeiro, segundo))) {
                if (futuro.state() == Future.State.SUCCESS) {
                    aceitos++;
                } else {
                    assertThat(futuro.exceptionNow()).isInstanceOf(FornecedorJaCadastradoException.class);
                }
            }
            return aceitos;
        } finally {
            pool.shutdown();
        }
    }

    private List<String> nomes(String busca, Boolean ativo) {
        return consultar.pesquisar(new FiltroFornecedores(busca, ativo), PedidoDePagina.de(0, 25)).itens().stream()
                .map(Fornecedor::nome)
                .toList();
    }

    private Fornecedor cadastrar(String nome, String cnpj) {
        return cadastrar.executar(new CadastrarFornecedor.Comando(nome, cnpj));
    }

    private String fornecedorDoLote(RegistrarEntradaNotaFiscal.Resultado entrada) {
        return lotes.buscarPorId(entrada.lotes().get(0).getId())
                .orElseThrow()
                .getOrigemCompra()
                .fornecedor();
    }

    private RegistrarEntradaNotaFiscal.Resultado lancar(String fornecedor, String numero, String lote) {
        return lancarNota.executar(new RegistrarEntradaNotaFiscal.Comando(
                fornecedor,
                numero,
                DIA,
                DIA,
                List.of(new RegistrarEntradaNotaFiscal.Item(
                        materiaPrima(), BigDecimal.TEN, lote, DIA, DIA.plusYears(1)))));
    }

    private UUID materiaPrima() {
        String codigo = "1100" + String.format("%05d", materiais.listarTodos().size() + 1);
        Material material = Material.criar(codigo, "Aço " + codigo, TipoMaterial.MATERIA_PRIMA, "kg", "teste");
        materiais.salvar(material);
        return material.getId();
    }
}
