package com.krsoliveira.pcp.application.consumo;

import static com.krsoliveira.pcp.application.comum.TrilhaDeAuditoriaEmMemoria.USUARIO_TESTE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.krsoliveira.pcp.application.comum.TrilhaDeAuditoriaEmMemoria;
import com.krsoliveira.pcp.application.lote.AlocacaoLoteRepositoryEmMemoria;
import com.krsoliveira.pcp.application.lote.LoteRepositoryEmMemoria;
import com.krsoliveira.pcp.application.material.MaterialRepositoryEmMemoria;
import com.krsoliveira.pcp.application.ordem.OrdemProducaoRepositoryEmMemoria;
import com.krsoliveira.pcp.domain.RegraDeNegocioException;
import com.krsoliveira.pcp.domain.auditoria.AcaoAuditoria;
import com.krsoliveira.pcp.domain.auditoria.EventoAuditoria;
import com.krsoliveira.pcp.domain.consumo.ConsumoMaterial;
import com.krsoliveira.pcp.domain.lote.Lote;
import com.krsoliveira.pcp.domain.lote.OrigemCompra;
import com.krsoliveira.pcp.domain.lote.StatusLote;
import com.krsoliveira.pcp.domain.material.Material;
import com.krsoliveira.pcp.domain.material.TipoMaterial;
import com.krsoliveira.pcp.domain.ordem.OrdemProducao;
import com.krsoliveira.pcp.domain.ordem.StatusOrdemProducao;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Critérios da spec docs/specs/2026-12-estorno-de-consumo.md; os que dependem do banco estão no teste de API. */
class EstornarConsumoMaterialTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 10, 3);
    private static final String MOTIVO = "Lote trocado";

    private ConsumoMaterialRepositoryEmMemoria consumos;
    private LoteRepositoryEmMemoria lotes;
    private OrdemProducaoRepositoryEmMemoria ordens;
    private AlocacaoLoteRepositoryEmMemoria alocacoes;
    private TrilhaDeAuditoriaEmMemoria trilha;
    private RegistrarConsumoMaterial registrar;
    private EstornarConsumoMaterial estornar;
    private Material aco;
    private OrdemProducao ordem;
    private Lote loteA;
    private Lote loteB;
    private ConsumoMaterial consumo;

    @BeforeEach
    void setUp() {
        consumos = new ConsumoMaterialRepositoryEmMemoria();
        lotes = new LoteRepositoryEmMemoria();
        alocacoes = new AlocacaoLoteRepositoryEmMemoria();
        trilha = new TrilhaDeAuditoriaEmMemoria();
        ordens = new OrdemProducaoRepositoryEmMemoria();
        var materiais = new MaterialRepositoryEmMemoria();
        registrar = new RegistrarConsumoMaterial(
                consumos,
                ordens,
                materiais,
                lotes,
                alocacoes,
                trilha.execucao(),
                Clock.fixed(HOJE.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC));
        estornar = new EstornarConsumoMaterial(consumos, ordens, materiais, lotes, alocacoes, trilha.execucao());

        aco = Material.criar("110000001", "Aço", TipoMaterial.MATERIA_PRIMA, "kg", USUARIO_TESTE);
        materiais.salvar(aco);
        ordem = OrdemProducao.criar(
                "OP-1", UUID.randomUUID(), UUID.randomUUID(), null, "CNC", 10, HOJE, HOJE.plusDays(5), USUARIO_TESTE);
        ordem.alterarStatusPara(StatusOrdemProducao.LIBERADA, USUARIO_TESTE);
        ordem.alterarStatusPara(StatusOrdemProducao.EM_PRODUCAO, USUARIO_TESTE);
        ordens.salvar(ordem);
        loteA = loteDeCompra("NF-A", "30");
        loteB = loteDeCompra("NF-B", "100");
        consumo = ConsumoMaterial.projetar(ordem.getId(), aco.getId(), new BigDecimal("80"), "kg", USUARIO_TESTE);
        consumos.salvar(consumo);
    }

    @Test
    @DisplayName("CA-02 e CA-03: cada lote recebe a própria quantidade, e o zerado volta a DISPONIVEL")
    void devolveACadaLote() {
        registrarConsumo("80", null, de(loteA, "30"), de(loteB, "50"));
        assertThat(loteA.getStatus()).isEqualTo(StatusLote.CONSUMIDO);

        estornarConsumo(MOTIVO);

        assertThat(loteA.getSaldo()).isEqualByComparingTo("30");
        assertThat(loteA.getStatus()).isEqualTo(StatusLote.DISPONIVEL);
        assertThat(loteB.getSaldo()).isEqualByComparingTo("100");
        assertThat(alocacoes.todas()).isEmpty();
    }

    @ParameterizedTest(name = "lote {0}")
    @EnumSource(
            value = StatusLote.class,
            names = {"BLOQUEADO", "VENCIDO"})
    @DisplayName("CA-03: lote bloqueado ou vencido recebe o saldo e mantém o status")
    void naoLiberaLoteRetido(StatusLote status) {
        registrarConsumo("80", null, de(loteB, "80"));
        if (status == StatusLote.BLOQUEADO) loteB.bloquear(USUARIO_TESTE);
        else loteB = lotes.salvar(gravadoComoVencido(loteB));

        estornarConsumo(MOTIVO);

        assertThat(loteB.getSaldo()).isEqualByComparingTo("100");
        assertThat(loteB.getStatus()).isEqualTo(status);
    }

    /** O sistema não grava VENCIDO (ADR-0044), mas há lotes antigos com ele. */
    private static Lote gravadoComoVencido(Lote lote) {
        return Lote.reconstituir(
                lote.getId(),
                lote.getNumeroLote(),
                lote.getMaterialId(),
                lote.getOrdemProducaoId(),
                lote.getOrigemCompra(),
                lote.getNotaFiscalId(),
                lote.getQuantidade(),
                lote.getSaldo(),
                lote.getUnidadeDeMedida(),
                lote.getDataFabricacao(),
                lote.getDataValidade(),
                StatusLote.VENCIDO,
                lote.getAssinatura());
    }

    @Test
    @DisplayName("CA-01: a linha volta a pendente, sem quantidade nem justificativa")
    void linhaVoltaAPendente() {
        registrarConsumo("70", "Sobrou material", de(loteB, "70"));

        estornarConsumo(MOTIVO);

        ConsumoMaterial estornado = consumos.buscarPorId(consumo.getId()).orElseThrow();
        assertThat(estornado.estaRegistrado()).isFalse();
        assertThat(estornado.getJustificativa()).isNull();
        assertThat(estornado.getJustificadoPor()).isNull();
        assertThat(estornado.getJustificadoEm()).isNull();
    }

    @Test
    @DisplayName("consumo registrado como zero é estornado sem lote a devolver")
    void consumoZero() {
        registrarConsumo("0", "Não foi usado");

        estornarConsumo(MOTIVO);

        assertThat(consumo.estaRegistrado()).isFalse();
        assertThat(trilha.eventos(AcaoAuditoria.LOTE_ESTORNADO)).isEmpty();
        assertThat(trilha.eventos(AcaoAuditoria.CONSUMO_ESTORNADO)).hasSize(1);
    }

    @Test
    @DisplayName("CA-10: a trilha guarda quem, o motivo, a quantidade, a justificativa anterior e os lotes")
    void trilhaDeAuditoria() {
        registrarConsumo("70", "Sobrou material", de(loteB, "70"));

        estornarConsumo("  " + MOTIVO + "  ");

        EventoAuditoria daOrdem =
                trilha.eventos(AcaoAuditoria.CONSUMO_ESTORNADO).get(0);
        assertThat(daOrdem.getUsuario()).isEqualTo(USUARIO_TESTE);
        assertThat(daOrdem.getEntidadeId()).isEqualTo(ordem.getId());
        assertThat(daOrdem.getDetalhes())
                .containsEntry("motivo", MOTIVO)
                .containsEntry("justificativaAnterior", "Sobrou material")
                .containsEntry("lotes", "L-NF-B: 70");
        EventoAuditoria doLote = trilha.eventos(AcaoAuditoria.LOTE_ESTORNADO).get(0);
        assertThat(doLote.getEntidadeId()).isEqualTo(loteB.getId());
        assertThat(doLote.getDetalhes()).containsEntry("motivo", MOTIVO).containsKey("saldo");
    }

    @Test
    @DisplayName("CA-07: linha pendente não é estornada")
    void linhaPendente() {
        assertThatThrownBy(() -> estornarConsumo(MOTIVO))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("já registrado");
        assertThat(trilha.eventos()).isEmpty();
    }

    @ParameterizedTest(name = "ordem {0}")
    @EnumSource(
            value = StatusOrdemProducao.class,
            names = {"CONCLUIDA", "CANCELADA"})
    @DisplayName("CA-07: ordem concluída ou cancelada recusa o estorno e nada muda")
    void ordemForaDeProducao(StatusOrdemProducao status) {
        registrarConsumo("80", null, de(loteB, "80"));
        if (status == StatusOrdemProducao.CONCLUIDA) ordem.concluir(BigDecimal.TEN, USUARIO_TESTE);
        else ordem.alterarStatusPara(StatusOrdemProducao.CANCELADA, USUARIO_TESTE);

        assertThatThrownBy(() -> estornarConsumo(MOTIVO))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("ordem em produção");

        assertThat(consumo.estaRegistrado()).isTrue();
        assertThat(loteB.getSaldo()).isEqualByComparingTo("20");
        assertThat(alocacoes.todas()).hasSize(1);
    }

    @Test
    @DisplayName("CA-08: consumo de outra ordem não é encontrado")
    void consumoDeOutraOrdem() {
        registrarConsumo("80", null, de(loteB, "80"));

        assertThatThrownBy(() -> estornar.executar(
                        new EstornarConsumoMaterial.Comando(UUID.randomUUID(), consumo.getId(), MOTIVO)))
                .isInstanceOf(ConsumoMaterialNaoEncontradoException.class);
        assertThat(loteB.getSaldo()).isEqualByComparingTo("20");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   "})
    @DisplayName("CA-09: motivo ausente é recusado também fora da API")
    void motivoObrigatorio(String motivo) {
        registrarConsumo("80", null, de(loteB, "80"));

        assertThatThrownBy(() -> estornarConsumo(motivo))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("motivo");
        assertThat(consumo.estaRegistrado()).isTrue();
    }

    @Test
    @DisplayName("CA-09: o motivo aceita 500 caracteres e recusa 501")
    void motivoNoLimite() {
        registrarConsumo("80", null, de(loteB, "80"));

        assertThatThrownBy(() -> estornarConsumo("x".repeat(501))).isInstanceOf(RegraDeNegocioException.class);
        estornarConsumo("x".repeat(500));

        assertThat(consumo.estaRegistrado()).isFalse();
    }

    private void registrarConsumo(
            String quantidade, String justificativa, RegistrarConsumoMaterial.Alocacao... usados) {
        registrar.executar(
                ordem.getId(),
                new RegistrarConsumoMaterial.Comando(
                        consumo.getId(), new BigDecimal(quantidade), justificativa, List.of(usados)));
    }

    private void estornarConsumo(String motivo) {
        estornar.executar(new EstornarConsumoMaterial.Comando(ordem.getId(), consumo.getId(), motivo));
    }

    private static RegistrarConsumoMaterial.Alocacao de(Lote lote, String quantidade) {
        return new RegistrarConsumoMaterial.Alocacao(lote.getId(), new BigDecimal(quantidade));
    }

    private Lote loteDeCompra(String nota, String quantidade) {
        Lote lote = Lote.receberCompra(
                "L-" + nota,
                aco.getId(),
                new OrigemCompra("Fornecedor", nota, HOJE.minusDays(10), HOJE.minusDays(5)),
                UUID.randomUUID(),
                new BigDecimal(quantidade),
                "kg",
                HOJE.minusDays(20),
                HOJE.plusMonths(6),
                USUARIO_TESTE);
        lotes.salvar(lote);
        return lote;
    }
}
