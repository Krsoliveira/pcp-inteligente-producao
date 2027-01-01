package com.krsoliveira.pcp.infrastructure.web;

import com.krsoliveira.pcp.application.layout.AlterarLayout;
import com.krsoliveira.pcp.application.layout.ConsultarLayouts;
import com.krsoliveira.pcp.application.layout.CriarLayout;
import com.krsoliveira.pcp.application.layout.ExcluirLayout;
import com.krsoliveira.pcp.domain.layout.RelatorioExportavel;
import com.krsoliveira.pcp.infrastructure.web.dto.AlterarLayoutRequest;
import com.krsoliveira.pcp.infrastructure.web.dto.CriarLayoutRequest;
import com.krsoliveira.pcp.infrastructure.web.dto.LayoutDeRelatorioResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * Layouts de colunas para exportar relatórios em PDF. Aqui basta ver algum dos relatórios; qual deles, e de quem é o
 * layout, o caso de uso confere.
 */
@RestController
@RequestMapping("/api/v1/layouts-de-relatorio")
@PreAuthorize("hasAnyAuthority('RELATORIO_CONSUMO_VISUALIZAR', 'ESTOQUE_VISUALIZAR')")
@Tag(name = "Layouts de relatório", description = "Colunas e orientação que cada pessoa guarda para exportar em PDF")
public class LayoutDeRelatorioController {

    private final ConsultarLayouts consultar;
    private final CriarLayout criar;
    private final AlterarLayout alterar;
    private final ExcluirLayout excluir;

    public LayoutDeRelatorioController(
            ConsultarLayouts consultar, CriarLayout criar, AlterarLayout alterar, ExcluirLayout excluir) {
        this.consultar = consultar;
        this.criar = criar;
        this.alterar = alterar;
        this.excluir = excluir;
    }

    @GetMapping
    @Operation(
            summary = "Listar os meus layouts de um relatório",
            description =
                    "Só os de quem está logado, em ordem alfabética. Não é paginada porque há no máximo 20 por relatório.")
    public List<LayoutDeRelatorioResponse> listarLayouts(@RequestParam RelatorioExportavel relatorio) {
        return consultar.executar(relatorio).stream()
                .map(LayoutDeRelatorioResponse::de)
                .toList();
    }

    @PostMapping
    @Operation(
            summary = "Guardar um layout",
            description =
                    "O nome não se repete no mesmo relatório, sem diferenciar maiúsculas (409). Com 20 layouts no "
                            + "relatório, 422.")
    public ResponseEntity<LayoutDeRelatorioResponse> criarLayout(@RequestBody @Valid CriarLayoutRequest request) {
        var layout = criar.executar(request.paraComando());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(layout.id())
                .toUri();
        return ResponseEntity.created(location).body(LayoutDeRelatorioResponse.de(layout));
    }

    @PutMapping("/{id}")
    @Operation(
            summary = "Alterar um layout",
            description =
                    "O layout de outra pessoa responde 404. Se a versão enviada não for a atual, 409 com o código "
                            + "EDICAO_CONCORRENTE.")
    public LayoutDeRelatorioResponse alterarLayout(
            @PathVariable UUID id, @RequestBody @Valid AlterarLayoutRequest request) {
        return LayoutDeRelatorioResponse.de(alterar.executar(request.paraComando(id)));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Excluir um layout", description = "É definitivo. O layout de outra pessoa responde 404.")
    public void excluirLayout(@PathVariable UUID id) {
        excluir.executar(id);
    }
}
