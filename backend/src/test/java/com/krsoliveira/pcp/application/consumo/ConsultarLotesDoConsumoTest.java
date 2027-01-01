package com.krsoliveira.pcp.application.consumo;

import static com.krsoliveira.pcp.application.comum.TrilhaDeAuditoriaEmMemoria.USUARIO_TESTE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.krsoliveira.pcp.application.lote.AlocacaoLoteRepositoryEmMemoria;
import com.krsoliveira.pcp.application.lote.LoteRepositoryEmMemoria;
import com.krsoliveira.pcp.domain.consumo.ConsumoMaterial;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Lotes do consumo, para o CA-15; os consumos com lotes estão em EstornoDeConsumoApiTest, com PostgreSQL real. */
class ConsultarLotesDoConsumoTest {

    private final ConsumoMaterialRepositoryEmMemoria consumos = new ConsumoMaterialRepositoryEmMemoria();
    private final ConsultarLotesDoConsumo consultar =
            new ConsultarLotesDoConsumo(consumos, new AlocacaoLoteRepositoryEmMemoria(), new LoteRepositoryEmMemoria());
    private final ConsumoMaterial consumo =
            ConsumoMaterial.projetar(UUID.randomUUID(), UUID.randomUUID(), new BigDecimal("80"), "kg", USUARIO_TESTE);

    @Test
    @DisplayName("linha pendente não tem lotes")
    void linhaPendente() {
        consumos.salvar(consumo);

        assertThat(consultar.executar(consumo.getOrdemProducaoId(), consumo.getId()))
                .isEmpty();
    }

    @Test
    @DisplayName("consumo de outra ordem não é encontrado")
    void outraOrdem() {
        consumos.salvar(consumo);

        assertThatThrownBy(() -> consultar.executar(UUID.randomUUID(), consumo.getId()))
                .isInstanceOf(ConsumoMaterialNaoEncontradoException.class);
    }
}
