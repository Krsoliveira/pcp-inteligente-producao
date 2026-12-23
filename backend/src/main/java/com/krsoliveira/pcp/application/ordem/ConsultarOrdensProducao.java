package com.krsoliveira.pcp.application.ordem;

import com.krsoliveira.pcp.domain.auditoria.Pagina;
import com.krsoliveira.pcp.domain.comum.PedidoDePagina;
import com.krsoliveira.pcp.domain.ordem.FiltroOrdens;
import com.krsoliveira.pcp.domain.ordem.OrdemProducao;
import com.krsoliveira.pcp.domain.ordem.OrdemProducaoRepository;
import com.krsoliveira.pcp.domain.ordem.OrdenacaoDeOrdens;

import java.util.List;
import java.util.UUID;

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

    /** Uma página das ordens mais recentes para as mais antigas. */
    public Pagina<OrdemProducao> pesquisar(FiltroOrdens filtro, PedidoDePagina pedido) {
        return pesquisar(filtro, OrdenacaoDeOrdens.MAIS_RECENTES, pedido);
    }

    /** Uma página de ordens, já filtrada pelo servidor (ver {@link PedidoDePagina} para os limites). */
    public Pagina<OrdemProducao> pesquisar(FiltroOrdens filtro, OrdenacaoDeOrdens ordenacao, PedidoDePagina pedido) {
        return repositorio.pesquisar(filtro, ordenacao, pedido);
    }
}
