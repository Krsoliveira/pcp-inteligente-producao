package com.krsoliveira.pcp.application.ordem;

import com.krsoliveira.pcp.application.comum.Detalhes;
import com.krsoliveira.pcp.application.comum.EdicaoConcorrenteException;
import com.krsoliveira.pcp.application.comum.ExecucaoAuditada;
import com.krsoliveira.pcp.application.consumo.ProjetarConsumoMaterial;
import com.krsoliveira.pcp.application.lista.ListaTecnicaNaoEncontradaException;
import com.krsoliveira.pcp.domain.RegraDeNegocioException;
import com.krsoliveira.pcp.domain.auditoria.AcaoAuditoria;
import com.krsoliveira.pcp.domain.auditoria.TipoEntidade;
import com.krsoliveira.pcp.domain.centro.CentroDeTrabalhoRepository;
import com.krsoliveira.pcp.domain.consumo.ConsumoMaterial;
import com.krsoliveira.pcp.domain.consumo.ConsumoMaterialRepository;
import com.krsoliveira.pcp.domain.lista.ListaTecnica;
import com.krsoliveira.pcp.domain.lista.ListaTecnicaRepository;
import com.krsoliveira.pcp.domain.material.MaterialRepository;
import com.krsoliveira.pcp.domain.ordem.OrdemProducao;
import com.krsoliveira.pcp.domain.ordem.OrdemProducaoRepository;
import com.krsoliveira.pcp.domain.ordem.TipoOrdem;
import com.krsoliveira.pcp.domain.ordem.TipoOrdemRepository;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * Caso de uso: editar o planejamento de uma ordem. Se a quantidade ou a lista técnica mudar, o consumo planejado é
 * refeito na mesma transação. A auditoria registra cada campo alterado (de → para).
 *
 * A ordem é lida travada: duas edições, ou uma edição e uma liberação, entram em fila, e a segunda é recusada
 * (ADR-0034).
 */
public class EditarOrdemProducao {

    private final OrdemProducaoRepository ordemRepository;
    private final ConsumoMaterialRepository consumoRepository;
    private final ProjetarConsumoMaterial projetarConsumoMaterial;
    private final ListaTecnicaRepository listaTecnicaRepository;
    private final TipoOrdemRepository tipoOrdemRepository;
    private final RegrasDaListaNaOrdem regrasDaLista;
    private final RegraDoCentroNaOrdem regraDoCentro;
    private final ExecucaoAuditada execucao;

    public EditarOrdemProducao(
            OrdemProducaoRepository ordemRepository,
            ConsumoMaterialRepository consumoRepository,
            ProjetarConsumoMaterial projetarConsumoMaterial,
            MaterialRepository materialRepository,
            ListaTecnicaRepository listaTecnicaRepository,
            TipoOrdemRepository tipoOrdemRepository,
            CentroDeTrabalhoRepository centroRepository,
            ExecucaoAuditada execucao) {
        this.ordemRepository = ordemRepository;
        this.consumoRepository = consumoRepository;
        this.projetarConsumoMaterial = projetarConsumoMaterial;
        this.listaTecnicaRepository = listaTecnicaRepository;
        this.tipoOrdemRepository = tipoOrdemRepository;
        this.regrasDaLista = new RegrasDaListaNaOrdem(listaTecnicaRepository, materialRepository);
        this.regraDoCentro = new RegraDoCentroNaOrdem(centroRepository);
        this.execucao = execucao;
    }

    /** @param versao versão da ordem quando a tela abriu a edição */
    public record Comando(
            UUID id,
            UUID listaTecnicaId,
            String centroDeTrabalho,
            int quantidade,
            LocalDate inicioPlanejado,
            LocalDate fimPlanejado,
            long versao) {}

    public OrdemProducao executar(Comando comando) {
        return execucao.executar(ctx -> {
            OrdemProducao ordem = ordemRepository
                    .buscarPorIdParaAtualizar(comando.id())
                    .orElseThrow(() -> new OrdemProducaoNaoEncontradaException(comando.id()));
            // Antes da versão: para quem perdeu a corrida com a liberação, este é o motivo que explica a recusa.
            ordem.exigirEmPlanejamento();
            EdicaoConcorrenteException.exigirVersaoAtual(
                    comando.versao(), ordem.getVersao(), "O planejamento da ordem %s".formatted(ordem.getCodigo()));

            boolean mudaLista = !ordem.getListaTecnicaId().equals(comando.listaTecnicaId());
            boolean refazConsumo = mudaLista || ordem.getQuantidade() != comando.quantidade();
            if (refazConsumo) {
                exigirConsumoSemRegistro(ordem);
            }
            Detalhes detalhes = Detalhes.vazio();
            if (mudaLista) {
                detalhes.mudanca(
                        "versaoListaTecnica",
                        versaoDaLista(ordem.getListaTecnicaId()),
                        validarListaNova(ordem, comando.listaTecnicaId()).getVersao());
            }

            String centroAntes = ordem.getCentroDeTrabalho();
            // A ordem pode manter o centro que já tem, mesmo desativado depois.
            if (comando.centroDeTrabalho() == null
                    || !centroAntes.equals(comando.centroDeTrabalho().trim())) {
                regraDoCentro.exigirCentroAtivo(comando.centroDeTrabalho());
            }
            int quantidadeAntes = ordem.getQuantidade();
            LocalDate inicioAntes = ordem.getInicioPlanejado();
            LocalDate fimAntes = ordem.getFimPlanejado();
            ordem.editar(
                    comando.listaTecnicaId(),
                    comando.centroDeTrabalho(),
                    comando.quantidade(),
                    comando.inicioPlanejado(),
                    comando.fimPlanejado(),
                    ctx.usuario());
            OrdemProducao salva = ordemRepository.salvar(ordem);
            if (refazConsumo) {
                consumoRepository.excluirDaOrdem(salva.getId());
                projetarConsumoMaterial.executar(new ProjetarConsumoMaterial.Comando(
                        salva.getId(), salva.getListaTecnicaId(), salva.getQuantidade(), ctx.usuario()));
            }

            registrarMudanca(detalhes, "centroDeTrabalho", centroAntes, salva.getCentroDeTrabalho());
            registrarMudanca(detalhes, "quantidade", quantidadeAntes, salva.getQuantidade());
            registrarMudanca(detalhes, "inicioPlanejado", inicioAntes, salva.getInicioPlanejado());
            registrarMudanca(detalhes, "fimPlanejado", fimAntes, salva.getFimPlanejado());
            ctx.registrar(
                    TipoEntidade.ORDEM_PRODUCAO, salva.getId(), salva.getCodigo(), AcaoAuditoria.ALTERADO, detalhes);
            return salva;
        });
    }

    /** Em planejamento não há como registrar consumo; se houver um, refazer as linhas apagaria a genealogia dele. */
    private void exigirConsumoSemRegistro(OrdemProducao ordem) {
        boolean temRegistro = consumoRepository.listarPorOrdemProducao(ordem.getId()).stream()
                .map(ConsumoMaterial::getQuantidadeConsumida)
                .anyMatch(Objects::nonNull);
        if (temRegistro) {
            throw new RegraDeNegocioException(
                    "A ordem já tem consumo registrado: a quantidade e a lista técnica não podem mudar.");
        }
    }

    /** Só a lista nova precisa estar em uso: a ordem pode manter a que já tem, mesmo retirada de uso depois. */
    private ListaTecnica validarListaNova(OrdemProducao ordem, UUID listaTecnicaId) {
        ListaTecnica lista = regrasDaLista.exigirVersaoEmUso(listaTecnicaId, ordem.getMaterialId());
        UUID tipoId = ordem.getTipoOrdemId();
        TipoOrdem tipo = tipoId == null
                ? null
                : tipoOrdemRepository
                        .buscarPorId(tipoId)
                        .orElseThrow(() -> new TipoOrdemNaoEncontradoException(tipoId));
        regrasDaLista.validarConsumoDeProdutoAcabado(lista, tipo);
        return lista;
    }

    private String versaoDaLista(UUID listaTecnicaId) {
        return listaTecnicaRepository
                .buscarPorId(listaTecnicaId)
                .map(ListaTecnica::getVersao)
                .orElseThrow(() -> new ListaTecnicaNaoEncontradaException(listaTecnicaId));
    }

    private static void registrarMudanca(Detalhes detalhes, String campo, Object antes, Object depois) {
        if (!antes.equals(depois)) {
            detalhes.mudanca(campo, antes, depois);
        }
    }
}
