package com.krsoliveira.pcp.application.consumo;

import static com.krsoliveira.pcp.application.comum.TrilhaDeAuditoriaEmMemoria.USUARIO_TESTE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.krsoliveira.pcp.application.lista.ListaTecnicaRepositoryEmMemoria;
import com.krsoliveira.pcp.domain.consumo.ConsumoMaterial;
import com.krsoliveira.pcp.domain.lista.ItemListaTecnica;
import com.krsoliveira.pcp.domain.lista.ListaTecnica;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ProjetarConsumoMaterialTest {

    private ListaTecnicaRepositoryEmMemoria listaTecnicaRepository;
    private ConsumoMaterialRepositoryEmMemoria consumoRepository;
    private ProjetarConsumoMaterial casoDeUso;

    private static final UUID MATERIAL_PA_ID = UUID.randomUUID();
    private static final UUID MATERIAL_MP1_ID = UUID.randomUUID();
    private static final UUID MATERIAL_MP2_ID = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        listaTecnicaRepository = new ListaTecnicaRepositoryEmMemoria();
        consumoRepository = new ConsumoMaterialRepositoryEmMemoria();
        casoDeUso = new ProjetarConsumoMaterial(consumoRepository, listaTecnicaRepository);
    }

    private ListaTecnica listaComBase(String base, String quantidadeDoItem) {
        ListaTecnica lista = ListaTecnica.criar(
                MATERIAL_PA_ID,
                1L,
                "v1",
                new BigDecimal(base),
                List.of(ItemListaTecnica.criar(MATERIAL_MP1_ID, new BigDecimal(quantidadeDoItem), "kg")),
                USUARIO_TESTE);
        listaTecnicaRepository.salvar(lista);
        return lista;
    }

    @Test
    @DisplayName(
            "com base 100, planeja quantidade do item ÷ base × quantidade da ordem (200 kg por 100 un, ordem de 50 = 100 kg)")
    void projetaComBase() {
        ListaTecnica lista = listaComBase("100", "200");

        List<ConsumoMaterial> consumos = casoDeUso.executar(
                new ProjetarConsumoMaterial.Comando(UUID.randomUUID(), lista.getId(), 50, USUARIO_TESTE));

        assertThat(consumos)
                .singleElement()
                .satisfies(c -> assertThat(c.getQuantidadePlanejada()).isEqualByComparingTo("100"));
    }

    @Test
    @DisplayName("a divisão arredonda para 4 casas")
    void arredondaAProjecao() {
        ListaTecnica lista = listaComBase("3", "1");

        List<ConsumoMaterial> consumos = casoDeUso.executar(
                new ProjetarConsumoMaterial.Comando(UUID.randomUUID(), lista.getId(), 1, USUARIO_TESTE));

        assertThat(consumos.get(0).getQuantidadePlanejada()).isEqualByComparingTo("0.3333");
    }

    @Test
    @DisplayName("componente que arredonda para zero numa ordem pequena é recusado com uma mensagem clara")
    void arredondaParaZero() {
        ListaTecnica lista = listaComBase("1000000", "0.001");

        assertThatThrownBy(() -> casoDeUso.executar(
                        new ProjetarConsumoMaterial.Comando(UUID.randomUUID(), lista.getId(), 1, USUARIO_TESTE)))
                .isInstanceOf(com.krsoliveira.pcp.domain.RegraDeNegocioException.class)
                .hasMessageContaining("arredonda para zero")
                .hasMessageContaining("aumente a quantidade da ordem");
        assertThat(consumoRepository.listarPorOrdemProducao(UUID.randomUUID())).isEmpty();
    }

    @Test
    @DisplayName("projeta consumos multiplicando quantidade de cada item pela quantidade da ordem")
    void projetaConsumosComMultiplicacao() {
        UUID ordemId = UUID.randomUUID();
        ListaTecnica lista = criarListaTecnicaComDoisItens();

        List<ConsumoMaterial> consumos =
                casoDeUso.executar(new ProjetarConsumoMaterial.Comando(ordemId, lista.getId(), 10, USUARIO_TESTE));

        assertThat(consumos).hasSize(2);
        assertThat(consumos.get(0).getOrdemProducaoId()).isEqualTo(ordemId);
        assertThat(consumos.get(0).getQuantidadeConsumida()).isNull();

        // MP1: 2.5kg por unidade × 10 = 25kg
        ConsumoMaterial consumoMp1 = consumos.stream()
                .filter(c -> MATERIAL_MP1_ID.equals(c.getMaterialId()))
                .findFirst()
                .orElseThrow();
        assertThat(consumoMp1.getQuantidadePlanejada()).isEqualByComparingTo(new BigDecimal("25.0"));

        // MP2: 0.5kg por unidade × 10 = 5kg
        ConsumoMaterial consumoMp2 = consumos.stream()
                .filter(c -> MATERIAL_MP2_ID.equals(c.getMaterialId()))
                .findFirst()
                .orElseThrow();
        assertThat(consumoMp2.getQuantidadePlanejada()).isEqualByComparingTo(new BigDecimal("5.0"));
    }

    @Test
    @DisplayName("persiste todos os consumos no repositório")
    void persisteConsumosNoRepositorio() {
        UUID ordemId = UUID.randomUUID();
        ListaTecnica lista = criarListaTecnicaComDoisItens();

        casoDeUso.executar(new ProjetarConsumoMaterial.Comando(ordemId, lista.getId(), 5, USUARIO_TESTE));

        assertThat(consumoRepository.listarPorOrdemProducao(ordemId)).hasSize(2);
    }

    private ListaTecnica criarListaTecnicaComDoisItens() {
        List<ItemListaTecnica> itens = List.of(
                ItemListaTecnica.criar(MATERIAL_MP1_ID, new BigDecimal("2.5"), "kg"),
                ItemListaTecnica.criar(MATERIAL_MP2_ID, new BigDecimal("0.5"), "kg"));
        ListaTecnica lista = ListaTecnica.criar(MATERIAL_PA_ID, 1L, "v1", itens, USUARIO_TESTE);
        listaTecnicaRepository.salvar(lista);
        return lista;
    }
}
