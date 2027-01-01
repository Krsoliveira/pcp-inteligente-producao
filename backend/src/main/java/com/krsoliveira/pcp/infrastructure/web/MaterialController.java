package com.krsoliveira.pcp.infrastructure.web;

import com.krsoliveira.pcp.application.material.CadastrarMaterial;
import com.krsoliveira.pcp.application.material.ConsultarMateriais;
import com.krsoliveira.pcp.application.material.DefinirEstoqueMinimo;
import com.krsoliveira.pcp.domain.comum.PedidoDePagina;
import com.krsoliveira.pcp.domain.material.FiltroMateriais;
import com.krsoliveira.pcp.domain.material.TipoMaterial;
import com.krsoliveira.pcp.infrastructure.web.dto.CadastrarMaterialRequest;
import com.krsoliveira.pcp.infrastructure.web.dto.DefinirEstoqueMinimoRequest;
import com.krsoliveira.pcp.infrastructure.web.dto.MaterialResponse;
import com.krsoliveira.pcp.infrastructure.web.dto.PaginaResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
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

@RestController
@RequestMapping("/api/v1/materiais")
@Tag(name = "Materiais", description = "Cadastro e consulta de materiais (PA, SA, MP)")
public class MaterialController {

    private final CadastrarMaterial cadastrarMaterial;
    private final ConsultarMateriais consultarMateriais;
    private final DefinirEstoqueMinimo definirEstoqueMinimo;

    public MaterialController(
            CadastrarMaterial cadastrarMaterial,
            ConsultarMateriais consultarMateriais,
            DefinirEstoqueMinimo definirEstoqueMinimo) {
        this.cadastrarMaterial = cadastrarMaterial;
        this.consultarMateriais = consultarMateriais;
        this.definirEstoqueMinimo = definirEstoqueMinimo;
    }

    @PreAuthorize("hasAuthority('MATERIAL_CADASTRAR')")
    @PostMapping
    @Operation(
            summary = "Cadastrar material",
            description =
                    "Registra um novo material (PA, SA ou MP). O código de 9 dígitos é gerado na faixa do tipo: 103 (acabado), 105 (semiacabado), 110 (matéria-prima).")
    public ResponseEntity<Void> cadastrar(@RequestBody @Valid CadastrarMaterialRequest request) {
        UUID id = cadastrarMaterial.executar(request.paraComando());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(id)
                .toUri();
        return ResponseEntity.created(location).build();
    }

    @PreAuthorize("hasAuthority('MATERIAL_DEFINIR_ESTOQUE_MINIMO')")
    @PutMapping("/{id}/estoque-minimo")
    @Operation(
            summary = "Definir o estoque mínimo do material",
            description =
                    "Na unidade do material, maior que zero, com até 4 casas decimais. Sem quantidade (nula), remove o "
                            + "mínimo. O mínimo só avisa: não bloqueia ordem nem consumo. Se a versão enviada não for a atual, 409 com "
                            + "o código EDICAO_CONCORRENTE.")
    public MaterialResponse definirMinimo(
            @PathVariable UUID id, @RequestBody @Valid DefinirEstoqueMinimoRequest request) {
        return MaterialResponse.de(definirEstoqueMinimo.executar(request.paraComando(id)));
    }

    @PreAuthorize("hasAuthority('MATERIAL_VISUALIZAR')")
    @GetMapping
    @Operation(
            summary = "Listar materiais",
            description = "O catálogo completo de materiais, que as telas usam para mostrar código e descrição. "
                    + "Para consultar, use GET /api/v1/materiais/pesquisa, que filtra e pagina no servidor (ADR-0015).")
    public ResponseEntity<List<MaterialResponse>> listar() {
        List<MaterialResponse> resposta = consultarMateriais.listarTodos().stream()
                .map(MaterialResponse::de)
                .toList();
        return ResponseEntity.ok(resposta);
    }

    @PreAuthorize("hasAuthority('MATERIAL_VISUALIZAR')")
    @GetMapping("/pesquisa")
    @Operation(
            summary = "Pesquisa materiais com filtro e paginação",
            description = "Filtra no servidor por trecho da descrição ou do código (aceita 103.000.001) e por tipo. "
                    + "Dos cadastrados mais recentemente para os mais antigos. Tamanho padrão 25, máximo 100.")
    public PaginaResponse<MaterialResponse> pesquisar(
            @RequestParam(required = false) String busca,
            @RequestParam(required = false) TipoMaterial tipo,
            @RequestParam(required = false) Integer pagina,
            @RequestParam(required = false) Integer tamanho) {
        var resultado =
                consultarMateriais.pesquisar(new FiltroMateriais(busca, tipo), PedidoDePagina.de(pagina, tamanho));
        return PaginaResponse.de(resultado, MaterialResponse::de);
    }

    @PreAuthorize("hasAuthority('MATERIAL_VISUALIZAR')")
    @GetMapping("/unidades")
    @Operation(
            summary = "Listar as unidades de medida já cadastradas",
            description = "Em maiúsculas, sem repetição e em ordem alfabética (materiais e itens de lista técnica). "
                    + "O cadastro as oferece como sugestão; a unidade nova continua permitida (ADR-0037).")
    public ResponseEntity<List<String>> unidades() {
        return ResponseEntity.ok(consultarMateriais.listarUnidadesDeMedida());
    }

    @PreAuthorize("hasAuthority('MATERIAL_VISUALIZAR')")
    @GetMapping("/{id}")
    @Operation(summary = "Buscar material por ID")
    public ResponseEntity<MaterialResponse> buscar(@PathVariable UUID id) {
        return ResponseEntity.ok(MaterialResponse.de(consultarMateriais.buscarPorId(id)));
    }
}
