package com.krsoliveira.pcp.infrastructure.web;

import com.krsoliveira.pcp.application.fornecedor.CadastrarFornecedor;
import com.krsoliveira.pcp.application.fornecedor.ConsultarFornecedores;
import com.krsoliveira.pcp.application.fornecedor.EditarFornecedor;
import com.krsoliveira.pcp.application.fornecedor.SituacaoDoFornecedor;
import com.krsoliveira.pcp.domain.comum.PedidoDePagina;
import com.krsoliveira.pcp.domain.fornecedor.FiltroFornecedores;
import com.krsoliveira.pcp.infrastructure.web.dto.CadastrarFornecedorRequest;
import com.krsoliveira.pcp.infrastructure.web.dto.EditarFornecedorRequest;
import com.krsoliveira.pcp.infrastructure.web.dto.FornecedorResponse;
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

/** Cadastro das empresas de quem se compra material (ADR-0050). */
@RestController
@RequestMapping("/api/v1/fornecedores")
@Tag(name = "Fornecedores", description = "Empresas de quem se compra material")
public class FornecedorController {

    /** Quem lança notas também consulta, para escolher o fornecedor. */
    private static final String PODE_CONSULTAR = "hasAnyAuthority('FORNECEDOR_VISUALIZAR', 'NOTA_FISCAL_REGISTRAR')";

    private final CadastrarFornecedor cadastrar;
    private final ConsultarFornecedores consultar;
    private final EditarFornecedor editar;
    private final SituacaoDoFornecedor situacao;

    public FornecedorController(
            CadastrarFornecedor cadastrar,
            ConsultarFornecedores consultar,
            EditarFornecedor editar,
            SituacaoDoFornecedor situacao) {
        this.cadastrar = cadastrar;
        this.consultar = consultar;
        this.editar = editar;
        this.situacao = situacao;
    }

    @PreAuthorize(PODE_CONSULTAR)
    @GetMapping
    @Operation(
            summary = "Pesquisar fornecedores",
            description =
                    "Filtra por trecho do nome ou do CNPJ e pela situação, em ordem alfabética. Tamanho padrão 25, máximo 100.")
    public PaginaResponse<FornecedorResponse> pesquisarFornecedores(
            @RequestParam(required = false) String busca,
            @RequestParam(required = false) Boolean ativo,
            @RequestParam(required = false) Integer pagina,
            @RequestParam(required = false) Integer tamanho) {
        return PaginaResponse.de(
                consultar.pesquisar(new FiltroFornecedores(busca, ativo), PedidoDePagina.de(pagina, tamanho)),
                FornecedorResponse::de);
    }

    @PreAuthorize(PODE_CONSULTAR)
    @GetMapping("/{id}")
    @Operation(summary = "Buscar fornecedor por ID")
    public FornecedorResponse buscarFornecedor(@PathVariable UUID id) {
        return FornecedorResponse.de(consultar.porId(id));
    }

    @PreAuthorize("hasAuthority('FORNECEDOR_CADASTRAR')")
    @PostMapping
    @Operation(
            summary = "Cadastrar fornecedor",
            description =
                    "Nasce ativo. O nome não se repete, sem diferenciar maiúsculas, nem com o de um desativado (409). "
                            + "O CNPJ é opcional, numérico ou alfanumérico, com ou sem pontuação, e também não se repete.")
    public ResponseEntity<FornecedorResponse> cadastrarFornecedor(
            @RequestBody @Valid CadastrarFornecedorRequest request) {
        var fornecedor = cadastrar.executar(request.paraComando());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(fornecedor.id())
                .toUri();
        return ResponseEntity.created(location).body(FornecedorResponse.de(fornecedor));
    }

    @PreAuthorize("hasAuthority('FORNECEDOR_EDITAR')")
    @PutMapping("/{id}")
    @Operation(
            summary = "Editar fornecedor",
            description = "O nome novo vale para todas as notas e lotes do fornecedor, inclusive os antigos. Sem CNPJ, "
                    + "apaga o gravado. Se a versão enviada não for a atual, 409 com o código EDICAO_CONCORRENTE.")
    public FornecedorResponse editarFornecedor(
            @PathVariable UUID id, @RequestBody @Valid EditarFornecedorRequest request) {
        return FornecedorResponse.de(editar.executar(request.paraComando(id)));
    }

    @PreAuthorize("hasAuthority('FORNECEDOR_DESATIVAR')")
    @PostMapping("/{id}/desativar")
    @Operation(
            summary = "Desativar fornecedor",
            description =
                    "Deixa de ser aceito em notas novas. As notas e os lotes dele não mudam. Já desativado devolve 422.")
    public FornecedorResponse desativarFornecedor(@PathVariable UUID id) {
        return FornecedorResponse.de(situacao.desativar(id));
    }

    @PreAuthorize("hasAuthority('FORNECEDOR_DESATIVAR')")
    @PostMapping("/{id}/reativar")
    @Operation(
            summary = "Reativar fornecedor",
            description = "Volta a ser aceito em notas novas. Já ativo devolve 422.")
    public FornecedorResponse reativarFornecedor(@PathVariable UUID id) {
        return FornecedorResponse.de(situacao.reativar(id));
    }
}
