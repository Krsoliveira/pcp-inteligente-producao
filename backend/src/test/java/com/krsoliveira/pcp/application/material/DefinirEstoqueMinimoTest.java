package com.krsoliveira.pcp.application.material;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.krsoliveira.pcp.application.comum.EdicaoConcorrenteException;
import com.krsoliveira.pcp.application.comum.TrilhaDeAuditoriaEmMemoria;
import com.krsoliveira.pcp.domain.RegraDeNegocioException;
import com.krsoliveira.pcp.domain.auditoria.AcaoAuditoria;
import com.krsoliveira.pcp.domain.auditoria.TipoEntidade;
import com.krsoliveira.pcp.domain.material.Material;
import com.krsoliveira.pcp.domain.material.TipoMaterial;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Definir, mudar e remover o estoque mínimo, com repositório em memória. */
class DefinirEstoqueMinimoTest {

    private final MaterialRepositoryEmMemoria repositorio = new MaterialRepositoryEmMemoria();
    private final TrilhaDeAuditoriaEmMemoria trilha = new TrilhaDeAuditoriaEmMemoria();
    private final DefinirEstoqueMinimo casoDeUso = new DefinirEstoqueMinimo(repositorio, trilha.execucao());
    private final Material material = Material.criar("110000001", "Aço", TipoMaterial.MATERIA_PRIMA, "kg", "teste");

    @BeforeEach
    void guardar() {
        repositorio.salvar(material);
    }

    @Test
    @DisplayName("CA-01, CA-08: definir, mudar e remover gravam o valor e registram de → para")
    void defineMudaERemove() {
        definir("500", 0);
        definir("600", 1);
        assertThat(atual().getEstoqueMinimo()).isEqualByComparingTo("600");

        definir(null, 2);

        assertThat(atual().getEstoqueMinimo()).isNull();
        assertThat(trilha.eventos()).hasSize(3).allSatisfy(e -> {
            assertThat(e.getTipoEntidade()).isEqualTo(TipoEntidade.MATERIAL);
            assertThat(e.getAcao()).isEqualTo(AcaoAuditoria.ALTERADO);
            assertThat(e.getReferencia()).isEqualTo("110000001");
        });
        assertThat(trilha.eventos())
                .extracting(e -> e.getDetalhes().get("estoqueMinimo"))
                .containsExactly(mudanca(null, "500"), mudanca("500", "600"), mudanca("600", null));
    }

    @Test
    @DisplayName("CA-08: salvar o mesmo valor, mesmo com outras casas decimais, não grava nem registra")
    void mesmoValor() {
        definir("500", 0);

        Material resposta = definir("500.0000", 1);

        assertThat(resposta.getVersao()).isEqualTo(1);
        assertThat(trilha.eventos()).hasSize(1);
    }

    @Test
    @DisplayName("CA-07: versão antiga é recusada e o primeiro valor fica")
    void versaoAntiga() {
        definir("500", 0);

        assertThatThrownBy(() -> definir("900", 0))
                .isInstanceOf(EdicaoConcorrenteException.class)
                .hasMessageContaining("110000001");

        assertThat(atual().getEstoqueMinimo()).isEqualByComparingTo("500");
        assertThat(trilha.eventos()).hasSize(1);
    }

    @Test
    @DisplayName("valor inválido ou material inexistente não registra nada")
    void recusas() {
        assertThatThrownBy(() -> definir("0", 0)).isInstanceOf(RegraDeNegocioException.class);
        assertThatThrownBy(() ->
                        casoDeUso.executar(new DefinirEstoqueMinimo.Comando(UUID.randomUUID(), BigDecimal.ONE, 0)))
                .isInstanceOf(MaterialNaoEncontradoException.class);
        assertThat(trilha.eventos()).isEmpty();
    }

    private Material definir(String quantidade, long versao) {
        return casoDeUso.executar(new DefinirEstoqueMinimo.Comando(
                material.getId(), quantidade == null ? null : new BigDecimal(quantidade), versao));
    }

    private Material atual() {
        return repositorio.buscarPorId(material.getId()).orElseThrow();
    }

    private static Map<String, Object> mudanca(String de, String para) {
        Map<String, Object> mudanca = new HashMap<>();
        mudanca.put("de", de);
        mudanca.put("para", para);
        return mudanca;
    }
}
