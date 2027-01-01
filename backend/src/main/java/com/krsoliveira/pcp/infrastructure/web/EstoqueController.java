package com.krsoliveira.pcp.infrastructure.web;

import com.krsoliveira.pcp.application.estoque.ConsultarEstoque;
import com.krsoliveira.pcp.domain.comum.PedidoDePagina;
import com.krsoliveira.pcp.domain.estoque.FiltroEstoque;
import com.krsoliveira.pcp.domain.material.FiltroMateriais;
import com.krsoliveira.pcp.domain.material.TipoMaterial;
import com.krsoliveira.pcp.infrastructure.web.dto.EstoqueResponse;
import com.krsoliveira.pcp.infrastructure.web.dto.PaginaResponse;
import com.krsoliveira.pcp.infrastructure.web.dto.ResumoEstoqueResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Estoque por material (ADR-0012): saldo calculado a partir dos lotes. */
@RestController
@PreAuthorize("hasAuthority('ESTOQUE_VISUALIZAR')")
@RequestMapping("/api/v1/estoque")
@Tag(name = "Estoque", description = "Posição de estoque por material, a partir dos saldos dos lotes")
public class EstoqueController {

    private final ConsultarEstoque consultarEstoque;
    private final Clock relogio;

    public EstoqueController(ConsultarEstoque consultarEstoque, Clock relogio) {
        this.consultarEstoque = consultarEstoque;
        this.relogio = relogio;
    }

    @GetMapping
    @Operation(
            summary = "Posição de estoque",
            description =
                    "Devolve todos os materiais de uma vez: esse uso é obsoleto, prefira GET /api/v1/estoque/pesquisa, que "
                            + "pagina, ou GET /api/v1/estoque/{materialId}. Continua disponível porque o contrato só cresce. "
                            + "Traz o saldo disponível (lotes disponíveis e dentro da validade), "
                            + "saldo indisponível (bloqueado ou vencido), próximo vencimento, última entrada e estoque mínimo. "
                            + "Só o saldo disponível é comparado com o mínimo.")
    public ResponseEntity<List<EstoqueResponse>> listar() {
        return ResponseEntity.ok(consultarEstoque.executar(LocalDate.now(relogio)).stream()
                .map(EstoqueResponse::de)
                .toList());
    }

    @GetMapping("/{materialId}")
    @Operation(
            summary = "Posição de estoque de um material",
            description =
                    "Os mesmos dados da pesquisa, para um material só. Material sem nenhum lote vem com saldo zero.")
    public EstoqueResponse buscar(@PathVariable UUID materialId) {
        return EstoqueResponse.de(consultarEstoque.porMaterial(materialId, LocalDate.now(relogio)));
    }

    @GetMapping("/pesquisa")
    @Operation(
            summary = "Pesquisa o estoque com filtro e paginação",
            description =
                    "Filtra por trecho do código (aceita 103.000.001) ou da descrição, por tipo e, opcionalmente, "
                            + "só materiais com saldo ou só os que estão abaixo do estoque mínimo. "
                            + "Dos materiais com entrada mais recente para os mais antigos. Tamanho padrão 25, máximo 100.")
    public PaginaResponse<EstoqueResponse> pesquisar(
            @RequestParam(required = false) String busca,
            @RequestParam(required = false) TipoMaterial tipo,
            @RequestParam(required = false) Boolean somenteComSaldo,
            @RequestParam(required = false) Boolean abaixoDoMinimo,
            @RequestParam(required = false) Integer pagina,
            @RequestParam(required = false) Integer tamanho) {
        var filtro = new FiltroEstoque(
                new FiltroMateriais(busca, tipo),
                Boolean.TRUE.equals(somenteComSaldo),
                Boolean.TRUE.equals(abaixoDoMinimo));
        var resultado = consultarEstoque.pesquisar(filtro, PedidoDePagina.de(pagina, tamanho), LocalDate.now(relogio));
        return PaginaResponse.de(resultado, EstoqueResponse::de);
    }

    @GetMapping("/resumo")
    @Operation(
            summary = "Alertas do estoque",
            description = "Materiais com lote vencendo nos próximos 30 dias, matérias-primas sem saldo disponível e "
                    + "materiais abaixo do estoque mínimo.")
    public ResumoEstoqueResponse resumo() {
        return ResumoEstoqueResponse.de(consultarEstoque.resumo(LocalDate.now(relogio)));
    }
}
