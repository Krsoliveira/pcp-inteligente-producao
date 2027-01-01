package com.krsoliveira.pcp.application.ordem;

import static com.krsoliveira.pcp.application.comum.TrilhaDeAuditoriaEmMemoria.USUARIO_TESTE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.krsoliveira.pcp.application.centro.CentroDeTrabalhoRepositoryEmMemoria;
import com.krsoliveira.pcp.application.comum.EdicaoConcorrenteException;
import com.krsoliveira.pcp.application.comum.TrilhaDeAuditoriaEmMemoria;
import com.krsoliveira.pcp.application.consumo.ConsumoMaterialRepositoryEmMemoria;
import com.krsoliveira.pcp.application.consumo.ProjetarConsumoMaterial;
import com.krsoliveira.pcp.application.lista.ListaTecnicaRepositoryEmMemoria;
import com.krsoliveira.pcp.application.material.MaterialRepositoryEmMemoria;
import com.krsoliveira.pcp.domain.RegraDeNegocioException;
import com.krsoliveira.pcp.domain.auditoria.AcaoAuditoria;
import com.krsoliveira.pcp.domain.auditoria.Assinatura;
import com.krsoliveira.pcp.domain.consumo.ConsumoMaterial;
import com.krsoliveira.pcp.domain.lista.ItemListaTecnica;
import com.krsoliveira.pcp.domain.lista.ListaTecnica;
import com.krsoliveira.pcp.domain.material.Material;
import com.krsoliveira.pcp.domain.material.TipoMaterial;
import com.krsoliveira.pcp.domain.ordem.OrdemProducao;
import com.krsoliveira.pcp.domain.ordem.StatusOrdemProducao;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Edição do planejamento da ordem com repositórios em memória. Corrida e transação ficam em EdicaoDaOrdemApiTest. */
class EditarOrdemProducaoTest {

    private static final UUID VIGA = UUID.randomUUID();
    private static final UUID ACO = UUID.randomUUID();
    private static final UUID ACABADO = UUID.randomUUID();
    private static final LocalDate INICIO = LocalDate.of(2026, 8, 10);
    private static final LocalDate FIM = LocalDate.of(2026, 8, 20);

    private final OrdemProducaoRepositoryEmMemoria ordens = new OrdemProducaoRepositoryEmMemoria();
    private final ListaTecnicaRepositoryEmMemoria listas = new ListaTecnicaRepositoryEmMemoria();
    private final ConsumoMaterialRepositoryEmMemoria consumos = new ConsumoMaterialRepositoryEmMemoria();
    private final MaterialRepositoryEmMemoria materiais = new MaterialRepositoryEmMemoria();
    private final TrilhaDeAuditoriaEmMemoria trilha = new TrilhaDeAuditoriaEmMemoria();
    private final ProjetarConsumoMaterial projetar = new ProjetarConsumoMaterial(consumos, listas);
    private final EditarOrdemProducao casoDeUso = new EditarOrdemProducao(
            ordens,
            consumos,
            projetar,
            materiais,
            listas,
            new TipoOrdemRepositoryEmMemoria(),
            new CentroDeTrabalhoRepositoryEmMemoria()
                    .com("Usinagem", false)
                    .com("Pintura", true)
                    .com("Estamparia", false),
            trilha.execucao());

    private ListaTecnica v1;
    private OrdemProducao ordem;

    @BeforeEach
    void ordemPlanejada() {
        material(VIGA, "103000001", TipoMaterial.PRODUTO_ACABADO);
        material(ACO, "110000001", TipoMaterial.MATERIA_PRIMA);
        material(ACABADO, "103000009", TipoMaterial.PRODUTO_ACABADO);
        v1 = listaAtiva(VIGA, "v1", ACO, "5");
        ordem = ordens.salvar(
                OrdemProducao.criar("PRD-000001", VIGA, v1.getId(), null, "Usinagem", 10, INICIO, FIM, USUARIO_TESTE));
        projetar.executar(new ProjetarConsumoMaterial.Comando(ordem.getId(), v1.getId(), 10, USUARIO_TESTE));
    }

    @Test
    @DisplayName("mudar a quantidade refaz o consumo planejado e registra só o que mudou")
    void mudaQuantidade() {
        OrdemProducao editada = editar(v1, "Usinagem", 20, FIM, 0);

        assertThat(editada.getQuantidade()).isEqualTo(20);
        assertThat(editada.getVersao()).isEqualTo(1);
        assertThat(planejado()).isEqualByComparingTo("100");
        assertThat(trilha.eventos(AcaoAuditoria.ALTERADO).getLast().getDetalhes())
                .isEqualTo(Map.of("quantidade", Map.of("de", 10, "para", 20)));
    }

    @Test
    @DisplayName("mudar só datas e centro não mexe no consumo planejado")
    void mudaDatasECentro() {
        UUID linha = linha().getId();

        editar(v1, "Pintura", 10, FIM.plusDays(5), 0);

        assertThat(linha().getId()).isEqualTo(linha);
        assertThat(trilha.eventos(AcaoAuditoria.ALTERADO).getLast().getDetalhes())
                .containsOnlyKeys("centroDeTrabalho", "fimPlanejado");
    }

    @Test
    @DisplayName("trocar a versão da lista refaz o consumo planejado pela nova")
    void mudaLista() {
        editar(listaAtiva(VIGA, "v2", ACO, "7"), "Usinagem", 10, FIM, 0);

        assertThat(planejado()).isEqualByComparingTo("70");
        assertThat(trilha.eventos(AcaoAuditoria.ALTERADO).getLast().getDetalhes())
                .isEqualTo(Map.of("versaoListaTecnica", Map.of("de", "v1", "para", "v2")));
    }

    @Test
    @DisplayName("a lista atual pode continuar, mesmo retirada de uso; a nova precisa estar ativa")
    void listaForaDeUso() {
        ListaTecnica emRevisao = lista(VIGA, "v2", ACO, "7");
        v1.obsoleter(USUARIO_TESTE);

        assertThat(editar(v1, "Usinagem", 20, FIM, 0).getQuantidade()).isEqualTo(20);
        assertThatThrownBy(() -> editar(emRevisao, "Usinagem", 20, FIM, 1))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("Só versões ativas");
    }

    @Test
    @DisplayName("recusa lista de outro material e lista que consome produto acabado sem o tipo Conversão")
    void listaProibida() {
        ListaTecnica deOutro = listaAtiva(ACABADO, "v1", ACO, "1");
        ListaTecnica consomeAcabado = listaAtiva(VIGA, "v3", ACABADO, "1");

        assertThatThrownBy(() -> editar(deOutro, "Usinagem", 10, FIM, 0)).hasMessageContaining("não é do material");
        assertThatThrownBy(() -> editar(consomeAcabado, "Usinagem", 10, FIM, 0)).hasMessageContaining("tipo Conversão");
        assertThat(ordem.getVersao()).isZero();
    }

    @ParameterizedTest
    @EnumSource(
            value = StatusOrdemProducao.class,
            names = {"LIBERADA", "CANCELADA"})
    @DisplayName("fora do planejamento recusa, mesmo com a versão antiga: o motivo é o status")
    void foraDoPlanejamento(StatusOrdemProducao status) {
        ordem.alterarStatusPara(status, USUARIO_TESTE);

        assertThatThrownBy(() -> editar(v1, "Usinagem", 20, FIM, 0))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("em planejamento");
    }

    @Test
    @DisplayName("versão antiga é recusada e nada muda")
    void versaoAntiga() {
        editar(v1, "Pintura", 10, FIM, 0);

        assertThatThrownBy(() -> editar(v1, "Usinagem", 99, FIM, 0)).isInstanceOf(EdicaoConcorrenteException.class);
        assertThat(ordem.getQuantidade()).isEqualTo(10);
        assertThat(planejado()).isEqualByComparingTo("50");
    }

    @Test
    @DisplayName("CA-04: a ordem mantém o centro desativado que já tem, mas só troca para um ativo")
    void centroDesativado() {
        assertThatThrownBy(() -> editar(v1, "Estamparia", 10, FIM, 0)).hasMessageContaining("desativado");
        assertThatThrownBy(() -> editar(v1, "Corte", 10, FIM, 0)).hasMessageContaining("não está cadastrado");
        assertThatThrownBy(() -> editar(v1, null, 10, FIM, 0)).hasMessageContaining("obrigatório");
        assertThat(ordens.buscarPorId(ordem.getId()).orElseThrow().getVersao()).isZero();

        assertThat(editar(v1, " Usinagem ", 20, FIM, 0).getCentroDeTrabalho()).isEqualTo("Usinagem");
        assertThat(editar(v1, "Pintura", 20, FIM, 1).getCentroDeTrabalho()).isEqualTo("Pintura");
    }

    @Test
    @DisplayName("com consumo registrado, não refaz as linhas")
    void consumoRegistrado() {
        linha().registrarConsumo(new BigDecimal("50"), null, USUARIO_TESTE);

        assertThatThrownBy(() -> editar(v1, "Usinagem", 20, FIM, 0)).hasMessageContaining("consumo registrado");
        assertThat(editar(v1, "Pintura", 10, FIM, 0).getCentroDeTrabalho()).isEqualTo("Pintura");
    }

    @Test
    @DisplayName("período invertido e ordem inexistente são recusados")
    void entradaInvalida() {
        assertThatThrownBy(() -> editar(v1, "Usinagem", 10, INICIO.minusDays(1), 0))
                .hasMessageContaining("fim planejada");
        assertThatThrownBy(() -> casoDeUso.executar(
                        new EditarOrdemProducao.Comando(UUID.randomUUID(), v1.getId(), "Usinagem", 10, INICIO, FIM, 0)))
                .isInstanceOf(OrdemProducaoNaoEncontradaException.class);
    }

    private OrdemProducao editar(ListaTecnica lista, String centro, int quantidade, LocalDate fim, long versao) {
        return casoDeUso.executar(
                new EditarOrdemProducao.Comando(ordem.getId(), lista.getId(), centro, quantidade, INICIO, fim, versao));
    }

    private ConsumoMaterial linha() {
        List<ConsumoMaterial> linhas = consumos.listarPorOrdemProducao(ordem.getId());
        assertThat(linhas).hasSize(1);
        return linhas.get(0);
    }

    private BigDecimal planejado() {
        return linha().getQuantidadePlanejada();
    }

    private void material(UUID id, String codigo, TipoMaterial tipo) {
        materiais.salvar(
                Material.reconstituir(id, codigo, "Material " + codigo, tipo, "kg", Assinatura.nova(USUARIO_TESTE)));
    }

    private ListaTecnica lista(UUID material, String versao, UUID componente, String quantidade) {
        ListaTecnica lista = ListaTecnica.criar(
                material,
                1L,
                versao,
                List.of(ItemListaTecnica.criar(componente, new BigDecimal(quantidade), "kg")),
                USUARIO_TESTE);
        listas.salvar(lista);
        return lista;
    }

    private ListaTecnica listaAtiva(UUID material, String versao, UUID componente, String quantidade) {
        ListaTecnica lista = lista(material, versao, componente, quantidade);
        lista.ativar(USUARIO_TESTE);
        return lista;
    }
}
