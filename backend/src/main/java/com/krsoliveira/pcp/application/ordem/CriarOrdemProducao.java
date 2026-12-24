package com.krsoliveira.pcp.application.ordem;

import com.krsoliveira.pcp.application.comum.Detalhes;
import com.krsoliveira.pcp.application.comum.ExecucaoAuditada;
import com.krsoliveira.pcp.application.consumo.ProjetarConsumoMaterial;
import com.krsoliveira.pcp.domain.auditoria.AcaoAuditoria;
import com.krsoliveira.pcp.domain.auditoria.TipoEntidade;
import com.krsoliveira.pcp.domain.centro.CentroDeTrabalhoRepository;
import com.krsoliveira.pcp.domain.consumo.ConsumoMaterial;
import com.krsoliveira.pcp.domain.lista.ListaTecnica;
import com.krsoliveira.pcp.domain.lista.ListaTecnicaRepository;
import com.krsoliveira.pcp.domain.material.Material;
import com.krsoliveira.pcp.domain.material.MaterialRepository;
import com.krsoliveira.pcp.domain.ordem.CodigoDaOrdem;
import com.krsoliveira.pcp.domain.ordem.OrdemProducao;
import com.krsoliveira.pcp.domain.ordem.OrdemProducaoRepository;
import com.krsoliveira.pcp.domain.ordem.SequenciaDeCodigoDaOrdem;
import com.krsoliveira.pcp.domain.ordem.TipoOrdem;
import com.krsoliveira.pcp.domain.ordem.TipoOrdemRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Caso de uso: criar uma ordem de produção. A ordem e seus consumos projetados pela
 * lista técnica são gravados juntos (atomicamente), com o usuário responsável.
 */
public class CriarOrdemProducao {

    private final OrdemProducaoRepository repositorio;
    private final ProjetarConsumoMaterial projetarConsumoMaterial;
    private final MaterialRepository materialRepository;
    private final RegrasDaListaNaOrdem regrasDaLista;
    private final RegraDoCentroNaOrdem regraDoCentro;
    private final TipoOrdemRepository tipoOrdemRepository;
    private final SequenciaDeCodigoDaOrdem sequencia;
    private final ExecucaoAuditada execucao;

    public CriarOrdemProducao(
            OrdemProducaoRepository repositorio,
            ProjetarConsumoMaterial projetarConsumoMaterial,
            MaterialRepository materialRepository,
            ListaTecnicaRepository listaTecnicaRepository,
            TipoOrdemRepository tipoOrdemRepository,
            CentroDeTrabalhoRepository centroRepository,
            SequenciaDeCodigoDaOrdem sequencia,
            ExecucaoAuditada execucao) {
        this.repositorio = repositorio;
        this.projetarConsumoMaterial = projetarConsumoMaterial;
        this.materialRepository = materialRepository;
        this.regrasDaLista = new RegrasDaListaNaOrdem(listaTecnicaRepository, materialRepository);
        this.tipoOrdemRepository = tipoOrdemRepository;
        this.regraDoCentro = new RegraDoCentroNaOrdem(centroRepository);
        this.sequencia = sequencia;
        this.execucao = execucao;
    }

    public OrdemProducao executar(Comando comando) {
        return execucao.executar(ctx -> {
            boolean codigoInformado =
                    comando.codigo() != null && !comando.codigo().isBlank();
            if (codigoInformado && repositorio.existePorCodigo(comando.codigo())) {
                throw new CodigoJaUtilizadoException(comando.codigo());
            }
            ListaTecnica lista = regrasDaLista.exigirVersaoEmUso(comando.listaTecnicaId(), comando.materialId());
            TipoOrdem tipo = buscarTipo(comando.tipoOrdemId());
            regrasDaLista.validarConsumoDeProdutoAcabado(lista, tipo);
            regraDoCentro.exigirCentroAtivo(comando.centroDeTrabalho());
            OrdemProducao ordem = OrdemProducao.criar(
                    codigoInformado ? comando.codigo() : gerarCodigo(tipo),
                    comando.materialId(),
                    comando.listaTecnicaId(),
                    comando.tipoOrdemId(),
                    comando.centroDeTrabalho(),
                    comando.quantidade(),
                    comando.inicioPlanejado(),
                    comando.fimPlanejado(),
                    ctx.usuario());
            OrdemProducao ordemSalva = repositorio.salvar(ordem);

            List<ConsumoMaterial> consumos = projetarConsumoMaterial.executar(new ProjetarConsumoMaterial.Comando(
                    ordemSalva.getId(), ordemSalva.getListaTecnicaId(), ordemSalva.getQuantidade(), ctx.usuario()));

            ctx.registrar(
                    TipoEntidade.ORDEM_PRODUCAO,
                    ordemSalva.getId(),
                    ordemSalva.getCodigo(),
                    AcaoAuditoria.CRIADO,
                    Detalhes.com("codigo", ordemSalva.getCodigo())
                            .e(
                                    "material",
                                    materialRepository
                                            .buscarPorId(ordemSalva.getMaterialId())
                                            .map(Material::getCodigo)
                                            .orElse(null))
                            .e("versaoListaTecnica", lista.getVersao())
                            .e("centroDeTrabalho", ordemSalva.getCentroDeTrabalho())
                            .e("quantidade", ordemSalva.getQuantidade())
                            .e("inicioPlanejado", ordemSalva.getInicioPlanejado())
                            .e("fimPlanejado", ordemSalva.getFimPlanejado())
                            .e("status", ordemSalva.getStatus())
                            .e("consumosProjetados", consumos.size()));
            return ordemSalva;
        });
    }

    private TipoOrdem buscarTipo(UUID tipoOrdemId) {
        return tipoOrdemId == null
                ? null
                : tipoOrdemRepository
                        .buscarPorIdParaUso(tipoOrdemId)
                        .orElseThrow(() -> new TipoOrdemNaoEncontradoException(tipoOrdemId));
    }

    /**
     * Pula os códigos já digitados no passado. O laço termina porque o contador só cresce; em geral dá uma volta, e
     * cada volta a mais é um código antigo no mesmo formato.
     */
    private String gerarCodigo(TipoOrdem tipo) {
        String sigla = CodigoDaOrdem.siglaPara(tipo);
        String codigo;
        do {
            codigo = CodigoDaOrdem.de(sigla, sequencia.proximoNumero(sigla));
        } while (repositorio.existePorCodigo(codigo));
        return codigo;
    }

    /**
     * Dados de entrada do caso de uso, desacoplados do formato HTTP.
     * @param codigo      opcional e obsoleto (ADR-0042); sem ele, o código é gerado pela sigla do tipo
     * @param tipoOrdemId categorização opcional da ordem (pode ser {@code null})
     */
    public record Comando(
            String codigo,
            UUID materialId,
            UUID listaTecnicaId,
            UUID tipoOrdemId,
            String centroDeTrabalho,
            int quantidade,
            LocalDate inicioPlanejado,
            LocalDate fimPlanejado) {}
}
