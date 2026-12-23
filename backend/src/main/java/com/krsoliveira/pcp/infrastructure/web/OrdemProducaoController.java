package com.krsoliveira.pcp.infrastructure.web;

import org.springframework.security.access.prepost.PreAuthorize;
import com.krsoliveira.pcp.application.ordem.AtualizarStatusOrdemProducao;
import com.krsoliveira.pcp.application.ordem.ConcluirOrdemProducao;
import com.krsoliveira.pcp.application.ordem.ConsultarOrdensProducao;
import com.krsoliveira.pcp.application.ordem.CriarOrdemProducao;
import com.krsoliveira.pcp.application.ordem.EditarOrdemProducao;
import com.krsoliveira.pcp.infrastructure.web.dto.AtualizarStatusRequest;
import com.krsoliveira.pcp.infrastructure.web.dto.ConcluirOrdemRequest;
import com.krsoliveira.pcp.infrastructure.web.dto.ConcluirOrdemResponse;
import com.krsoliveira.pcp.domain.comum.PedidoDePagina;
import com.krsoliveira.pcp.domain.ordem.FiltroOrdens;
import com.krsoliveira.pcp.domain.ordem.OrdenacaoDeOrdens;
import com.krsoliveira.pcp.domain.ordem.StatusOrdemProducao;
import com.krsoliveira.pcp.infrastructure.web.dto.CriarOrdemProducaoRequest;
import com.krsoliveira.pcp.infrastructure.web.dto.EditarOrdemProducaoRequest;
import com.krsoliveira.pcp.infrastructure.web.dto.OrdemProducaoResponse;
import com.krsoliveira.pcp.infrastructure.web.dto.PaginaResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.time.Clock;
import com.krsoliveira.pcp.domain.ordem.OrdemProducao;

/**
 * Porta de ENTRADA HTTP: traduz requisições em chamadas aos casos de uso e
 * resultados em respostas JSON. Nenhuma regra de negócio vive aqui.
 */
@RestController
@RequestMapping("/api/v1/ordens-producao")
@Tag(name = "Ordens de Produção", description = "Criação e acompanhamento de ordens de produção")
public class OrdemProducaoController {

    private final CriarOrdemProducao criarOrdemProducao;
    private final EditarOrdemProducao editarOrdemProducao;
    private final ConsultarOrdensProducao consultarOrdensProducao;
    private final AtualizarStatusOrdemProducao atualizarStatusOrdemProducao;
    private final ConcluirOrdemProducao concluirOrdemProducao;
    private final Clock relogio;

    public OrdemProducaoController(CriarOrdemProducao criarOrdemProducao,
                                   EditarOrdemProducao editarOrdemProducao,
                                   ConsultarOrdensProducao consultarOrdensProducao,
                                   AtualizarStatusOrdemProducao atualizarStatusOrdemProducao,
                                   ConcluirOrdemProducao concluirOrdemProducao,
                                   Clock relogio) {
        this.criarOrdemProducao = criarOrdemProducao;
        this.editarOrdemProducao = editarOrdemProducao;
        this.consultarOrdensProducao = consultarOrdensProducao;
        this.atualizarStatusOrdemProducao = atualizarStatusOrdemProducao;
        this.concluirOrdemProducao = concluirOrdemProducao;
        this.relogio = relogio;
    }

    @PreAuthorize("hasAuthority('ORDEM_CRIAR')")
    @PostMapping
    @Operation(summary = "Cria uma ordem de produção",
            description = "A ordem nasce com status PLANEJADA. O código deve ser único. O centro de trabalho precisa "
                    + "estar cadastrado e ativo (422).")
    public ResponseEntity<OrdemProducaoResponse> criar(@Valid @RequestBody CriarOrdemProducaoRequest request,
                                                       UriComponentsBuilder uriBuilder) {
        var ordem = criarOrdemProducao.executar(request.paraComando());
        URI location = uriBuilder.path("/api/v1/ordens-producao/{id}").buildAndExpand(ordem.getId()).toUri();
        return ResponseEntity.created(location).body(resposta(ordem));
    }

    @PreAuthorize("hasAuthority('ORDEM_VISUALIZAR')")
    @GetMapping
    @Operation(summary = "Lista todas as ordens de produção, sem paginação (obsoleto)",
            deprecated = true,
            description = "Devolve todas as ordens de uma vez. Use GET /api/v1/ordens-producao/pesquisa, que filtra e "
                    + "pagina no servidor. Continua disponível em /api/v1 porque o contrato só cresce (ADR-0015).")
    public List<OrdemProducaoResponse> listar() {
        return consultarOrdensProducao.listar().stream()
                .map(this::resposta)
                .toList();
    }

    @PreAuthorize("hasAuthority('ORDEM_VISUALIZAR')")
    @GetMapping("/pesquisa")
    @Operation(summary = "Pesquisa ordens com filtro e paginação",
            description = "Filtra no servidor por trecho do código (busca), por status e pelo período do início "
                    + "planejado (de/ate, datas inclusivas; período invertido devolve 422) e devolve uma página, "
                    + "das ordens mais recentes para as mais antigas. Tamanho padrão 25, máximo 100; "
                    + "valores fora desses limites são corrigidos. Com atrasadas=true devolve só as ordens abertas depois "
                    + "do fim planejado (as mesmas que o resumo do dashboard conta). centro filtra pelo nome exato do centro de "
                    + "trabalho; fimDe/fimAte filtram pelo fim planejado (datas inclusivas; período invertido devolve 422). "
                    + "ordenacao=FIM_PLANEJADO traz primeiro o fim planejado mais antigo (a mais atrasada); sem ela, as mais recentes.")
    public PaginaResponse<OrdemProducaoResponse> pesquisar(
            @RequestParam(required = false) String busca,
            @RequestParam(required = false) StatusOrdemProducao status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate,
            @RequestParam(required = false) Boolean atrasadas,
            @RequestParam(required = false) String centro,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fimDe,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fimAte,
            @RequestParam(required = false) OrdenacaoDeOrdens ordenacao,
            @RequestParam(required = false) Integer pagina,
            @RequestParam(required = false) Integer tamanho) {
        LocalDate atrasadasEm = Boolean.TRUE.equals(atrasadas) ? LocalDate.now(relogio) : null;
        var resultado = consultarOrdensProducao.pesquisar(
                new FiltroOrdens(busca, status, de, ate, atrasadasEm, centro, fimDe, fimAte),
                ordenacao == null ? OrdenacaoDeOrdens.MAIS_RECENTES : ordenacao, PedidoDePagina.de(pagina, tamanho));
        return PaginaResponse.de(resultado, this::resposta);
    }

    @PreAuthorize("hasAuthority('ORDEM_VISUALIZAR')")
    @GetMapping("/{id}")
    @Operation(summary = "Busca uma ordem de produção pelo id")
    public OrdemProducaoResponse porId(@PathVariable UUID id) {
        return resposta(consultarOrdensProducao.porId(id));
    }

    @PreAuthorize("hasAuthority('ORDEM_EDITAR')")
    @PutMapping("/{id}")
    @Operation(summary = "Edita uma ordem em planejamento",
            description = "Altera a versão da lista técnica, o centro de trabalho, a quantidade e as datas. Se a lista ou a "
                    + "quantidade mudar, o consumo planejado é refeito. Uma lista nova precisa ser do mesmo material e estar "
                    + "ativa, e um centro novo precisa estar cadastrado e ativo. Fora do planejamento devolve 422; se a "
                    + "versão enviada não for a atual, 409 com o código "
                    + "EDICAO_CONCORRENTE.")
    public OrdemProducaoResponse editar(@PathVariable UUID id,
                                        @Valid @RequestBody EditarOrdemProducaoRequest request) {
        return resposta(editarOrdemProducao.executar(request.paraComando(id)));
    }

    @PreAuthorize("hasAuthority('ORDEM_ATUALIZAR_STATUS')")
    @PatchMapping("/{id}/status")
    @Operation(summary = "Avança ou cancela o status de uma ordem",
            description = "Transições válidas: PLANEJADA→LIBERADA→EM_PRODUCAO; "
                    + "CANCELADA é permitida a partir de qualquer estado não terminal. "
                    + "Para concluir, use POST /{id}/concluir.")
    public OrdemProducaoResponse atualizarStatus(@PathVariable UUID id,
                                                 @Valid @RequestBody AtualizarStatusRequest request) {
        return resposta(atualizarStatusOrdemProducao.executar(id, request.status()));
    }

    @PreAuthorize("hasAuthority('ORDEM_CONCLUIR')")
    @PostMapping("/{id}/concluir")
    @Operation(summary = "Concluir ordem de produção",
            description = "Valida que todos os consumos de material estão registrados e justificados, "
                    + "define a quantidade produzida e gera um lote rastreável automaticamente.")
    public ResponseEntity<ConcluirOrdemResponse> concluir(@PathVariable UUID id,
                                                           @Valid @RequestBody ConcluirOrdemRequest request) {
        ConcluirOrdemProducao.Resultado resultado =
                concluirOrdemProducao.executar(request.paraComando(id));
        return ResponseEntity.ok(ConcluirOrdemResponse.de(resultado, LocalDate.now(relogio)));
    }

    private OrdemProducaoResponse resposta(OrdemProducao ordem) {
        return OrdemProducaoResponse.de(ordem, LocalDate.now(relogio));
    }
}
