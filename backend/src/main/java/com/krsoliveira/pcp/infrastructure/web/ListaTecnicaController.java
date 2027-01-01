package com.krsoliveira.pcp.infrastructure.web;

import com.krsoliveira.pcp.application.lista.AtivarListaTecnica;
import com.krsoliveira.pcp.application.lista.CadastrarListaTecnica;
import com.krsoliveira.pcp.application.lista.CompararListasTecnicas;
import com.krsoliveira.pcp.application.lista.ConsultarListaTecnica;
import com.krsoliveira.pcp.application.lista.RetirarListaTecnicaDeUso;
import com.krsoliveira.pcp.application.material.ConsultarMateriais;
import com.krsoliveira.pcp.domain.auditoria.Pagina;
import com.krsoliveira.pcp.domain.comum.PedidoDePagina;
import com.krsoliveira.pcp.domain.lista.FiltroListasTecnicas;
import com.krsoliveira.pcp.domain.lista.ListaTecnica;
import com.krsoliveira.pcp.domain.lista.StatusListaTecnica;
import com.krsoliveira.pcp.domain.material.Material;
import com.krsoliveira.pcp.infrastructure.web.dto.CadastrarListaTecnicaRequest;
import com.krsoliveira.pcp.infrastructure.web.dto.ComparacaoDeVersoesResponse;
import com.krsoliveira.pcp.infrastructure.web.dto.ListaTecnicaResponse;
import com.krsoliveira.pcp.infrastructure.web.dto.PaginaResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/v1/listas-tecnicas")
@Tag(name = "Listas Técnicas", description = "Gestão de BOM (Bill of Materials) versionada")
public class ListaTecnicaController {

    private final CadastrarListaTecnica cadastrarListaTecnica;
    private final AtivarListaTecnica ativarListaTecnica;
    private final RetirarListaTecnicaDeUso retirarListaTecnicaDeUso;
    private final CompararListasTecnicas compararListasTecnicas;
    private final ConsultarListaTecnica consultarListaTecnica;
    private final ConsultarMateriais consultarMateriais;

    public ListaTecnicaController(
            CadastrarListaTecnica cadastrarListaTecnica,
            AtivarListaTecnica ativarListaTecnica,
            RetirarListaTecnicaDeUso retirarListaTecnicaDeUso,
            CompararListasTecnicas compararListasTecnicas,
            ConsultarListaTecnica consultarListaTecnica,
            ConsultarMateriais consultarMateriais) {
        this.cadastrarListaTecnica = cadastrarListaTecnica;
        this.ativarListaTecnica = ativarListaTecnica;
        this.retirarListaTecnicaDeUso = retirarListaTecnicaDeUso;
        this.compararListasTecnicas = compararListasTecnicas;
        this.consultarListaTecnica = consultarListaTecnica;
        this.consultarMateriais = consultarMateriais;
    }

    /** Converte as listas carregando os materiais citados de uma vez, para nomeá-los na resposta. */
    private List<ListaTecnicaResponse> respostas(List<ListaTecnica> listas) {
        Map<UUID, Material> materiais = consultarMateriais.porIds(ListaTecnicaResponse.materiaisCitados(listas));
        return listas.stream()
                .map(lista -> ListaTecnicaResponse.de(lista, materiais))
                .toList();
    }

    @PreAuthorize("hasAuthority('LISTA_CADASTRAR')")
    @PostMapping
    @Operation(
            summary = "Cadastrar lista técnica",
            description =
                    "Cria uma nova BOM em status EM_REVISAO para o material informado. versaoDeOrigemId é opcional: "
                            + "a versão do mesmo material que serviu de ponto de partida, registrada na trilha. Os componentes "
                            + "são sempre os enviados em itens.")
    public ResponseEntity<Void> cadastrar(@RequestBody @Valid CadastrarListaTecnicaRequest request) {
        UUID id = cadastrarListaTecnica.executar(request.paraComando());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(id)
                .toUri();
        return ResponseEntity.created(location).build();
    }

    @PreAuthorize("hasAuthority('LISTA_ATIVAR')")
    @PatchMapping("/{id}/ativar")
    @Operation(
            summary = "Ativar lista técnica",
            description = "Ativa uma versão em revisão. Não afeta as outras versões do material: várias "
                    + "podem estar ativas ao mesmo tempo (ADR-0019).")
    public ResponseEntity<Void> ativar(@PathVariable UUID id) {
        ativarListaTecnica.executar(id);
        return ResponseEntity.noContent().build();
    }

    @PreAuthorize("hasAuthority('LISTA_RETIRAR_DE_USO')")
    @PatchMapping("/{id}/retirar-de-uso")
    @Operation(
            summary = "Retirar lista técnica de uso",
            description = "Torna OBSOLETA uma versão ATIVA. É decisão do usuário: ativar outra versão não "
                    + "retira nenhuma.")
    public ResponseEntity<Void> retirarDeUso(@PathVariable UUID id) {
        retirarListaTecnicaDeUso.executar(id);
        return ResponseEntity.noContent().build();
    }

    @PreAuthorize("hasAnyAuthority('LISTA_VISUALIZAR_ATIVAS', 'LISTA_VISUALIZAR_TODAS')")
    @GetMapping("/pesquisa")
    @Operation(
            summary = "Pesquisa listas técnicas com filtro e paginação",
            description =
                    "Filtra no servidor por material e status, das criadas mais recentemente para as mais antigas. "
                            + "Tamanho padrão 25, máximo 100.")
    public PaginaResponse<ListaTecnicaResponse> pesquisar(
            @RequestParam(required = false) UUID materialId,
            @RequestParam(required = false) StatusListaTecnica status,
            @RequestParam(required = false) Integer pagina,
            @RequestParam(required = false) Integer tamanho) {
        var resultado = consultarListaTecnica.pesquisar(
                new FiltroListasTecnicas(materialId, status), PedidoDePagina.de(pagina, tamanho));
        List<ListaTecnicaResponse> itens = respostas(resultado.itens());
        return PaginaResponse.de(
                new Pagina<>(itens, resultado.pagina(), resultado.tamanho(), resultado.total()), item -> item);
    }

    @PreAuthorize(
            "hasAuthority('LISTA_COMPARAR') and hasAnyAuthority('LISTA_VISUALIZAR_ATIVAS', 'LISTA_VISUALIZAR_TODAS')")
    @GetMapping("/comparar")
    @Operation(
            summary = "Compara duas versões da mesma lista técnica",
            description = "Devolve os componentes adicionados, removidos, alterados (quantidade ou unidade) e "
                    + "iguais entre as versões a e b. Versões de listas diferentes ou a mesma versão duas vezes "
                    + "devolvem 422. Exige LISTA_COMPARAR; versão que o usuário não pode ver devolve 404 (ADR-0020).")
    public ComparacaoDeVersoesResponse comparar(@RequestParam UUID a, @RequestParam UUID b) {
        return ComparacaoDeVersoesResponse.de(compararListasTecnicas.executar(a, b));
    }

    @PreAuthorize("hasAnyAuthority('LISTA_VISUALIZAR_ATIVAS', 'LISTA_VISUALIZAR_TODAS')")
    @GetMapping("/{id}")
    @Operation(summary = "Buscar lista técnica por ID")
    public ResponseEntity<ListaTecnicaResponse> buscar(@PathVariable UUID id) {
        return ResponseEntity.ok(
                respostas(List.of(consultarListaTecnica.buscarPorId(id))).getFirst());
    }

    @PreAuthorize("hasAnyAuthority('LISTA_VISUALIZAR_ATIVAS', 'LISTA_VISUALIZAR_TODAS')")
    @GetMapping
    @Operation(
            summary = "Listar listas técnicas",
            description = "Com materialId, todas as versões de lista técnica daquele material. Sem materialId, devolve "
                    + "todas as listas de uma vez: esse uso é obsoleto, prefira GET /api/v1/listas-tecnicas/pesquisa, "
                    + "que filtra e pagina no servidor. Continua disponível porque o contrato só cresce (ADR-0015).")
    public ResponseEntity<List<ListaTecnicaResponse>> listar(@RequestParam(required = false) UUID materialId) {
        var listas = materialId == null
                ? consultarListaTecnica.listarTodas()
                : consultarListaTecnica.listarPorMaterial(materialId);
        return ResponseEntity.ok(respostas(listas));
    }
}
