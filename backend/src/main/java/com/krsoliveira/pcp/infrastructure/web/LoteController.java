package com.krsoliveira.pcp.infrastructure.web;

import com.krsoliveira.pcp.application.lote.ConsultarLotes;
import com.krsoliveira.pcp.application.lote.RastrearLote;
import com.krsoliveira.pcp.application.material.ConsultarMateriais;
import com.krsoliveira.pcp.application.ordem.ConsultarOrdensProducao;
import com.krsoliveira.pcp.domain.comum.PedidoDePagina;
import com.krsoliveira.pcp.domain.lote.FiltroLotes;
import com.krsoliveira.pcp.domain.lote.Lote;
import com.krsoliveira.pcp.domain.lote.StatusLote;
import com.krsoliveira.pcp.domain.material.Material;
import com.krsoliveira.pcp.infrastructure.web.dto.LoteResponse;
import com.krsoliveira.pcp.infrastructure.web.dto.PaginaResponse;
import com.krsoliveira.pcp.infrastructure.web.dto.RastreabilidadeLoteResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Lotes nascem ao concluir ordens de produção ou nos itens das notas fiscais de entrada
 * (ver {@link NotaFiscalController}). Este controller consulta e rastreia os lotes.
 */
@RestController
@PreAuthorize("hasAuthority('ESTOQUE_VISUALIZAR')")
@RequestMapping("/api/v1/lotes")
@Tag(name = "Lotes", description = "Consulta e rastreabilidade de lotes de produção e de compra")
public class LoteController {

    private final ConsultarLotes consultarLotes;
    private final RastrearLote rastrearLote;
    private final ConsultarMateriais consultarMateriais;
    private final ConsultarOrdensProducao consultarOrdens;
    private final Clock relogio;

    public LoteController(
            ConsultarLotes consultarLotes,
            RastrearLote rastrearLote,
            ConsultarMateriais consultarMateriais,
            ConsultarOrdensProducao consultarOrdens,
            Clock relogio) {
        this.consultarLotes = consultarLotes;
        this.rastrearLote = rastrearLote;
        this.consultarMateriais = consultarMateriais;
        this.consultarOrdens = consultarOrdens;
        this.relogio = relogio;
    }

    @GetMapping
    @Operation(
            summary = "Listar lotes",
            description =
                    "Sem filtro, devolve todos os lotes de uma vez: esse uso é obsoleto, prefira GET /api/v1/lotes/pesquisa, "
                            + "que filtra e pagina no servidor. Continua disponível porque o contrato só cresce (ADR-0015). "
                            + "Filtros: ordemProducaoId (lote gerado pela ordem); "
                            + "materialId (todos os lotes do material, do mais novo ao mais antigo; obsoleto, a pesquisa pagina); "
                            + "materialId com disponiveis=true (lotes que podem ser alocados a um consumo: "
                            + "disponíveis, com saldo e dentro da validade, em ordem FEFO).")
    public ResponseEntity<List<LoteResponse>> listar(
            @RequestParam(required = false) UUID ordemProducaoId,
            @RequestParam(required = false) UUID materialId,
            @RequestParam(defaultValue = "false") boolean disponiveis) {
        LocalDate hoje = LocalDate.now(relogio);
        List<Lote> lotes;
        if (ordemProducaoId != null) {
            lotes = consultarLotes.listarPorOrdem(ordemProducaoId);
        } else if (materialId != null && disponiveis) {
            lotes = consultarLotes.listarDisponiveisParaConsumo(materialId, hoje);
        } else if (materialId != null) {
            lotes = consultarLotes.listarPorMaterial(materialId);
        } else {
            lotes = consultarLotes.listarTodos();
        }
        return ResponseEntity.ok(
                lotes.stream().map(lote -> LoteResponse.de(lote, hoje)).toList());
    }

    @GetMapping("/pesquisa")
    @Operation(
            summary = "Pesquisa lotes com filtro e paginação",
            description =
                    "Filtra no servidor por trecho do número do lote, da nota fiscal ou do fornecedor (busca), por status e por material, dos mais "
                            + "recentes para os mais antigos. O disponível que passou da validade conta como VENCIDO. Com vencendo=true devolve só os disponíveis, com saldo e que vencem nos "
                            + "próximos 30 dias, do que vence primeiro para o último. "
                            + "Com indisponiveis=true devolve só os bloqueados ou vencidos que têm saldo. Cada lote traz o código e a descrição do material, e o de produção, o código da ordem. "
                            + "Tamanho padrão 25, máximo 100; valores fora desses limites são corrigidos.")
    public PaginaResponse<LoteResponse> pesquisar(
            @RequestParam(required = false) String busca,
            @RequestParam(required = false) StatusLote status,
            @RequestParam(required = false) UUID materialId,
            @RequestParam(required = false) Boolean vencendo,
            @RequestParam(required = false) Boolean indisponiveis,
            @RequestParam(required = false) Integer pagina,
            @RequestParam(required = false) Integer tamanho) {
        LocalDate hoje = LocalDate.now(relogio);
        var resultado = consultarLotes.pesquisar(
                new FiltroLotes(
                        busca,
                        status,
                        materialId,
                        Boolean.TRUE.equals(vencendo),
                        Boolean.TRUE.equals(indisponiveis),
                        hoje),
                PedidoDePagina.de(pagina, tamanho));
        Map<UUID, Material> materiais = consultarMateriais.porIds(
                resultado.itens().stream().map(Lote::getMaterialId).collect(Collectors.toSet()));
        Map<UUID, String> codigosDasOrdens = consultarOrdens.codigosPorId(resultado.itens().stream()
                .map(Lote::getOrdemProducaoId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet()));
        return PaginaResponse.de(
                resultado,
                lote -> LoteResponse.de(
                        lote,
                        materiais.get(lote.getMaterialId()),
                        lote.ehDeCompra() ? null : codigosDasOrdens.get(lote.getOrdemProducaoId()),
                        hoje));
    }

    @GetMapping("/{id}/rastreabilidade")
    @Operation(
            summary = "Genealogia do lote",
            description = "Origens: de quais lotes saiu cada material consumido para produzir o lote. "
                    + "Destinos: em quais ordens o lote foi usado e quais lotes elas geraram.")
    public ResponseEntity<RastreabilidadeLoteResponse> rastrear(@PathVariable UUID id) {
        return ResponseEntity.ok(RastreabilidadeLoteResponse.de(rastrearLote.executar(id)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Buscar lote por ID")
    public ResponseEntity<LoteResponse> buscar(@PathVariable UUID id) {
        return ResponseEntity.ok(LoteResponse.de(consultarLotes.porId(id), LocalDate.now(relogio)));
    }
}
