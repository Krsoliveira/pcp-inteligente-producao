package com.krsoliveira.pcp.application.ordem;

import com.krsoliveira.pcp.domain.auditoria.Pagina;
import com.krsoliveira.pcp.domain.comum.PedidoDePagina;
import com.krsoliveira.pcp.domain.ordem.FiltroOrdens;
import com.krsoliveira.pcp.domain.ordem.OrdemProducao;
import com.krsoliveira.pcp.domain.ordem.OrdemProducaoRepository;
import com.krsoliveira.pcp.domain.ordem.OrdenacaoDeOrdens;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Caso de uso: consultas de ordens de produção (por id e listagem).
 */
public class ConsultarOrdensProducao {

    private final OrdemProducaoRepository repositorio;

    public ConsultarOrdensProducao(OrdemProducaoRepository repositorio) {
        this.repositorio = repositorio;
    }

    public OrdemProducao porId(UUID id) {
        return repositorio.buscarPorId(id)
                .orElseThrow(() -> new OrdemProducaoNaoEncontradaException(id));
    }

    public List<OrdemProducao> listar() {
        return repositorio.listarTodas();
    }

    /** O código de cada ordem, numa consulta só, para quem lista registros ligados a várias ordens. */
    public Map<UUID, String> codigosPorId(Collection<UUID> ids) {
        return repositorio.buscarPorIds(ids).stream()
                .collect(Collectors.toMap(OrdemProducao::getId, OrdemProducao::getCodigo));
    }

    /** Uma página das ordens mais recentes para as mais antigas. */
    public Pagina<OrdemProducao> pesquisar(FiltroOrdens filtro, PedidoDePagina pedido) {
        return pesquisar(filtro, OrdenacaoDeOrdens.MAIS_RECENTES, pedido);
    }

    /** Uma página de ordens, já filtrada pelo servidor (ver {@link PedidoDePagina} para os limites). */
    public Pagina<OrdemProducao> pesquisar(FiltroOrdens filtro, OrdenacaoDeOrdens ordenacao, PedidoDePagina pedido) {
        return repositorio.pesquisar(filtro, ordenacao, pedido);
    }
}
