package com.krsoliveira.pcp.infrastructure.persistence;

import com.krsoliveira.pcp.BancoDeTesteIsolado;
import com.krsoliveira.pcp.application.fornecedor.CadastrarFornecedor;
import com.krsoliveira.pcp.application.fornecedor.ConsultarFornecedores;
import com.krsoliveira.pcp.application.fornecedor.FornecedorJaCadastradoException;
import com.krsoliveira.pcp.domain.auditoria.Assinatura;
import com.krsoliveira.pcp.domain.comum.PedidoDePagina;
import com.krsoliveira.pcp.domain.fornecedor.FiltroFornecedores;
import com.krsoliveira.pcp.domain.fornecedor.Fornecedor;
import com.krsoliveira.pcp.domain.fornecedor.FornecedorRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

/** O que só o PostgreSQL real prova no cadastro de fornecedores: pesquisa e concorrência. */
@SpringBootTest
@BancoDeTesteIsolado
class FornecedoresNoBancoTest {

    private static final int REPETICOES = 5;

    @Autowired
    private CadastrarFornecedor cadastrar;
    @Autowired
    private FornecedorRepository fornecedores;
    @Autowired
    private ConsultarFornecedores consultar;

    @Test
    @DisplayName("pesquisa por trecho do nome ou do CNPJ, com ou sem pontuação, e por situação, em ordem alfabética")
    void pesquisa() {
        cadastrar("Pesquisa Zinco 100%", null);
        cadastrar("Pesquisa Aço", "12.ABC.345/01DE-35");
        fornecedores.salvar(new Fornecedor(UUID.randomUUID(), "Pesquisa Tinta", null, false, Assinatura.nova("teste"), 0));

        assertThat(nomes("pesquisa", null)).containsExactly("Pesquisa Aço", "Pesquisa Tinta", "Pesquisa Zinco 100%");
        assertThat(nomes("PESQUISA", true)).containsExactly("Pesquisa Aço", "Pesquisa Zinco 100%");
        assertThat(nomes("pesquisa", false)).containsExactly("Pesquisa Tinta");
        assertThat(nomes("12.abc.345", null)).containsExactly("Pesquisa Aço");
        assertThat(nomes("100%", null)).containsExactly("Pesquisa Zinco 100%");
        assertThat(nomes("./-", null)).isEmpty();
    }

    @Test
    @DisplayName("dois cadastros simultâneos com o mesmo nome, ou com o mesmo CNPJ, não passam juntos")
    void cadastrosSimultaneos() throws Exception {
        String cnpj = "11222333000181";
        for (int i = 0; i < REPETICOES; i++) {
            String nome = "Simultâneo " + i;
            assertThat(emParalelo(() -> cadastrar(nome, null), () -> cadastrar(nome.toUpperCase(), null))).isEqualTo(1);
        }
        assertThat(emParalelo(() -> cadastrar("CNPJ um", cnpj), () -> cadastrar("CNPJ dois", cnpj))).isEqualTo(1);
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
                .map(Fornecedor::nome).toList();
    }

    private Fornecedor cadastrar(String nome, String cnpj) {
        return cadastrar.executar(new CadastrarFornecedor.Comando(nome, cnpj));
    }
}
