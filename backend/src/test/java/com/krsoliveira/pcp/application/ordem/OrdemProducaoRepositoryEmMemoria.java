package com.krsoliveira.pcp.application.ordem;

import com.krsoliveira.pcp.domain.auditoria.Pagina;
import com.krsoliveira.pcp.domain.comum.PedidoDePagina;
import com.krsoliveira.pcp.domain.ordem.AtrasoPorCentro;
import com.krsoliveira.pcp.domain.ordem.FiltroOrdens;
import com.krsoliveira.pcp.domain.ordem.OrdemProducao;
import com.krsoliveira.pcp.domain.ordem.OrdemProducaoRepository;
import com.krsoliveira.pcp.domain.ordem.OrdenacaoDeOrdens;
import com.krsoliveira.pcp.domain.ordem.StatusOrdemProducao;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Implementação FAKE da porta para testes de caso de uso: um HashMap no lugar
 * do PostgreSQL. É a recompensa prática da Clean Architecture — testar a
 * orquestração sem subir banco nem Spring.
 */
public class OrdemProducaoRepositoryEmMemoria implements OrdemProducaoRepository {

    private final Map<UUID, OrdemProducao> dados = new HashMap<>();

    @Override
    public OrdemProducao salvar(OrdemProducao ordem) {
        dados.put(ordem.getId(), ordem);
        return ordem;
    }

    @Override
    public Optional<OrdemProducao> buscarPorId(UUID id) {
        return Optional.ofNullable(dados.get(id));
    }

    @Override
    public Optional<OrdemProducao> buscarPorIdParaAtualizar(UUID id) {
        return buscarPorId(id);
    }

    @Override
    public List<OrdemProducao> buscarPorIds(Collection<UUID> ids) {
        return ids.stream().map(dados::get).filter(Objects::nonNull).toList();
    }

    @Override
    public List<OrdemProducao> listarTodas() {
        return new ArrayList<>(dados.values());
    }

    @Override
    public Pagina<OrdemProducao> pesquisar(FiltroOrdens filtro, OrdenacaoDeOrdens ordenacao, PedidoDePagina pedido) {
        Comparator<OrdemProducao> sequencia = switch (ordenacao) {
            case MAIS_RECENTES ->
                Comparator.comparing(OrdemProducao::getCriadaEm)
                        .thenComparing(OrdemProducao::getCodigo)
                        .reversed();
            case FIM_PLANEJADO ->
                Comparator.comparing(OrdemProducao::getFimPlanejado).thenComparing(OrdemProducao::getCodigo);
        };
        List<OrdemProducao> filtradas = dados.values().stream()
                .filter(o -> filtro.status() == null || o.getStatus() == filtro.status())
                .filter(o -> filtro.busca() == null
                        || o.getCodigo().toLowerCase().contains(filtro.busca().toLowerCase()))
                .filter(o -> filtro.de() == null || !o.getInicioPlanejado().isBefore(filtro.de()))
                .filter(o -> filtro.ate() == null || !o.getInicioPlanejado().isAfter(filtro.ate()))
                .filter(o -> filtro.atrasadasEm() == null || o.estaAtrasada(filtro.atrasadasEm()))
                .filter(o -> filtro.centroDeTrabalho() == null
                        || o.getCentroDeTrabalho().equals(filtro.centroDeTrabalho()))
                .filter(o -> filtro.fimDe() == null || !o.getFimPlanejado().isBefore(filtro.fimDe()))
                .filter(o -> filtro.fimAte() == null || !o.getFimPlanejado().isAfter(filtro.fimAte()))
                .sorted(sequencia)
                .toList();
        int de = (int) Math.min(pedido.deslocamento(), filtradas.size());
        int ate = Math.min(de + pedido.tamanho(), filtradas.size());
        return new Pagina<>(filtradas.subList(de, ate), pedido.pagina(), pedido.tamanho(), filtradas.size());
    }

    @Override
    public Map<StatusOrdemProducao, Long> contarPorStatus() {
        Map<StatusOrdemProducao, Long> contagem = new EnumMap<>(StatusOrdemProducao.class);
        dados.values().forEach(o -> contagem.merge(o.getStatus(), 1L, Long::sum));
        return contagem;
    }

    @Override
    public List<OrdemProducao> listarComFimPlanejadoEntre(LocalDate de, LocalDate ate) {
        return dados.values().stream()
                .filter(o -> !o.getFimPlanejado().isBefore(de)
                        && !o.getFimPlanejado().isAfter(ate))
                .toList();
    }

    @Override
    public List<AtrasoPorCentro> atrasadasPorCentro(LocalDate hoje) {
        Map<String, List<OrdemProducao>> porCentro = dados.values().stream()
                .filter(o -> o.estaAtrasada(hoje))
                .collect(Collectors.groupingBy(OrdemProducao::getCentroDeTrabalho));
        return porCentro.entrySet().stream()
                .map(e -> new AtrasoPorCentro(
                        e.getKey(),
                        e.getValue().size(),
                        e.getValue().stream()
                                .map(OrdemProducao::getFimPlanejado)
                                .min(Comparator.naturalOrder())
                                .orElseThrow()))
                .sorted(Comparator.comparingLong(AtrasoPorCentro::ordensAtrasadas)
                        .reversed()
                        .thenComparing(AtrasoPorCentro::centroDeTrabalho))
                .toList();
    }

    @Override
    public long contarAtrasadas(LocalDate hoje) {
        return dados.values().stream().filter(o -> o.estaAtrasada(hoje)).count();
    }

    @Override
    public boolean existePorCodigo(String codigo) {
        return dados.values().stream().anyMatch(o -> o.getCodigo().equals(codigo));
    }

    @Override
    public long contarTodas() {
        return dados.size();
    }
}
