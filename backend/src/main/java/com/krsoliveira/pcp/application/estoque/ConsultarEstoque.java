package com.krsoliveira.pcp.application.estoque;

import com.krsoliveira.pcp.application.material.MaterialNaoEncontradoException;
import com.krsoliveira.pcp.domain.auditoria.Pagina;
import com.krsoliveira.pcp.domain.comum.PedidoDePagina;
import com.krsoliveira.pcp.domain.estoque.ConsultaEstoque;
import com.krsoliveira.pcp.domain.estoque.FiltroEstoque;
import com.krsoliveira.pcp.domain.estoque.PosicaoEstoque;
import com.krsoliveira.pcp.domain.estoque.ResumoEstoque;
import com.krsoliveira.pcp.domain.lote.FiltroLotes;
import com.krsoliveira.pcp.domain.material.Material;
import com.krsoliveira.pcp.domain.material.MaterialRepository;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Caso de uso: estoque por material — todos os materiais, inclusive os sem saldo, com a
 * posição calculada a partir dos lotes. Ordenado por código.
 */
public class ConsultarEstoque {

    private final ConsultaEstoque consultaEstoque;
    private final MaterialRepository materialRepository;

    public ConsultarEstoque(ConsultaEstoque consultaEstoque, MaterialRepository materialRepository) {
        this.consultaEstoque = consultaEstoque;
        this.materialRepository = materialRepository;
    }

    public record ItemEstoque(Material material, PosicaoEstoque posicao) {

        /** O filtro e o resumo fazem a mesma conta no banco; EstoqueEmSqlTest garante que as duas concordam. */
        public boolean abaixoDoMinimo() {
            return material.estaAbaixoDoMinimo(posicao.saldoDisponivel());
        }
    }

    public List<ItemEstoque> executar(LocalDate hoje) {
        Map<UUID, PosicaoEstoque> posicoes = consultaEstoque.posicoes(hoje).stream()
                .collect(Collectors.toMap(PosicaoEstoque::materialId, Function.identity()));
        return materialRepository.listarTodos().stream()
                .sorted(Comparator.comparing(Material::getCodigo))
                .map(m -> new ItemEstoque(m, posicoes.getOrDefault(m.getId(), PosicaoEstoque.vazia(m.getId()))))
                .toList();
    }

    /** O estoque de um material só, sem ler os lotes dos outros. */
    public ItemEstoque porMaterial(UUID materialId, LocalDate hoje) {
        Material material = materialRepository
                .buscarPorId(materialId)
                .orElseThrow(() -> new MaterialNaoEncontradoException(materialId));
        return new ItemEstoque(material, consultaEstoque.posicaoDe(materialId, hoje));
    }

    /** Uma página do estoque que atende ao filtro, na ordem de {@link ConsultaEstoque#pesquisar}. */
    public Pagina<ItemEstoque> pesquisar(FiltroEstoque filtro, PedidoDePagina pedido, LocalDate hoje) {
        Pagina<PosicaoEstoque> posicoes = consultaEstoque.pesquisar(filtro, pedido, hoje);
        List<UUID> ids =
                posicoes.itens().stream().map(PosicaoEstoque::materialId).toList();
        Map<UUID, Material> materiais = materialRepository.buscarPorIds(ids).stream()
                .collect(Collectors.toMap(Material::getId, Function.identity()));
        return new Pagina<>(
                posicoes.itens().stream()
                        .map(p -> new ItemEstoque(materiais.get(p.materialId()), p))
                        .toList(),
                posicoes.pagina(),
                posicoes.tamanho(),
                posicoes.total());
    }

    public ResumoEstoque resumo(LocalDate hoje) {
        return consultaEstoque.resumo(hoje, hoje.plusDays(FiltroLotes.DIAS_ALERTA_DE_VENCIMENTO));
    }
}
