package com.krsoliveira.pcp.infrastructure.web;

import com.krsoliveira.pcp.application.centro.CadastrarCentroDeTrabalho;
import com.krsoliveira.pcp.application.centro.ConsultarCentrosDeTrabalho;
import com.krsoliveira.pcp.application.centro.EditarCentroDeTrabalho;
import com.krsoliveira.pcp.application.centro.SituacaoDoCentroDeTrabalho;
import com.krsoliveira.pcp.domain.centro.FiltroCentros;
import com.krsoliveira.pcp.domain.comum.PedidoDePagina;
import com.krsoliveira.pcp.infrastructure.web.dto.CadastrarCentroDeTrabalhoRequest;
import com.krsoliveira.pcp.infrastructure.web.dto.CentroDeTrabalhoResponse;
import com.krsoliveira.pcp.infrastructure.web.dto.EditarCentroDeTrabalhoRequest;
import com.krsoliveira.pcp.infrastructure.web.dto.PaginaResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** Cadastro dos postos e linhas que executam as ordens (ADR-0043). */
@RestController
@RequestMapping("/api/v1/centros-de-trabalho")
@Tag(name = "Centros de trabalho", description = "Postos e linhas de produção que executam as ordens")
public class CentroDeTrabalhoController {

    /** Quem cria ou edita ordens também consulta, para escolher o centro. */
    private static final String PODE_CONSULTAR = "hasAnyAuthority('CENTRO_VISUALIZAR', 'ORDEM_CRIAR', 'ORDEM_EDITAR')";

    private final CadastrarCentroDeTrabalho cadastrar;
    private final ConsultarCentrosDeTrabalho consultar;
    private final EditarCentroDeTrabalho editar;
    private final SituacaoDoCentroDeTrabalho situacao;

    public CentroDeTrabalhoController(
            CadastrarCentroDeTrabalho cadastrar,
            ConsultarCentrosDeTrabalho consultar,
            EditarCentroDeTrabalho editar,
            SituacaoDoCentroDeTrabalho situacao) {
        this.cadastrar = cadastrar;
        this.consultar = consultar;
        this.editar = editar;
        this.situacao = situacao;
    }

    @PreAuthorize(PODE_CONSULTAR)
    @GetMapping
    @Operation(
            summary = "Pesquisar centros de trabalho",
            description =
                    "Filtra por trecho do nome e pela situação, em ordem alfabética. Tamanho padrão 25, máximo 100.")
    public PaginaResponse<CentroDeTrabalhoResponse> pesquisarCentros(
            @RequestParam(required = false) String busca,
            @RequestParam(required = false) Boolean ativo,
            @RequestParam(required = false) Integer pagina,
            @RequestParam(required = false) Integer tamanho) {
        return PaginaResponse.de(
                consultar.pesquisar(new FiltroCentros(busca, ativo), PedidoDePagina.de(pagina, tamanho)),
                CentroDeTrabalhoResponse::de);
    }

    @PreAuthorize(PODE_CONSULTAR)
    @GetMapping("/{id}")
    @Operation(summary = "Buscar centro de trabalho por ID")
    public CentroDeTrabalhoResponse buscarCentro(@PathVariable UUID id) {
        return CentroDeTrabalhoResponse.de(consultar.porId(id));
    }

    @PreAuthorize("hasAuthority('CENTRO_CADASTRAR')")
    @PostMapping
    @Operation(
            summary = "Cadastrar centro de trabalho",
            description =
                    "Nasce ativo. O nome não se repete, sem diferenciar maiúsculas, nem com o de um desativado (409).")
    public ResponseEntity<CentroDeTrabalhoResponse> cadastrarCentro(
            @RequestBody @Valid CadastrarCentroDeTrabalhoRequest request) {
        var centro = cadastrar.executar(request.paraComando());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(centro.id())
                .toUri();
        return ResponseEntity.created(location).body(CentroDeTrabalhoResponse.de(centro));
    }

    @PreAuthorize("hasAuthority('CENTRO_EDITAR')")
    @PutMapping("/{id}")
    @Operation(
            summary = "Editar centro de trabalho",
            description =
                    "O nome novo vale para todas as ordens do centro, inclusive as antigas. Se a versão enviada não for "
                            + "a atual, 409 com o código EDICAO_CONCORRENTE.")
    public CentroDeTrabalhoResponse editarCentro(
            @PathVariable UUID id, @RequestBody @Valid EditarCentroDeTrabalhoRequest request) {
        return CentroDeTrabalhoResponse.de(editar.executar(request.paraComando(id)));
    }

    @PreAuthorize("hasAuthority('CENTRO_DESATIVAR')")
    @PostMapping("/{id}/desativar")
    @Operation(
            summary = "Desativar centro de trabalho",
            description =
                    "Deixa de aceitar ordens novas. As ordens que já o usam não mudam. Já desativado devolve 422.")
    public CentroDeTrabalhoResponse desativarCentro(@PathVariable UUID id) {
        return CentroDeTrabalhoResponse.de(situacao.desativar(id));
    }

    @PreAuthorize("hasAuthority('CENTRO_DESATIVAR')")
    @PostMapping("/{id}/reativar")
    @Operation(
            summary = "Reativar centro de trabalho",
            description = "Volta a aceitar ordens novas. Já ativo devolve 422.")
    public CentroDeTrabalhoResponse reativarCentro(@PathVariable UUID id) {
        return CentroDeTrabalhoResponse.de(situacao.reativar(id));
    }
}
