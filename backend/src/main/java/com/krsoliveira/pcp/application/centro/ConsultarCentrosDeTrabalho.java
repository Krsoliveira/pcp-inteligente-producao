package com.krsoliveira.pcp.application.centro;

import com.krsoliveira.pcp.domain.centro.CentroDeTrabalho;
import com.krsoliveira.pcp.domain.centro.CentroDeTrabalhoRepository;
import com.krsoliveira.pcp.domain.centro.FiltroCentros;
import com.krsoliveira.pcp.domain.auditoria.Pagina;
import com.krsoliveira.pcp.domain.comum.PedidoDePagina;

import java.util.UUID;

/** Caso de uso: consultar os centros de trabalho. */
public class ConsultarCentrosDeTrabalho {

    private final CentroDeTrabalhoRepository centros;

    public ConsultarCentrosDeTrabalho(CentroDeTrabalhoRepository centros) {
        this.centros = centros;
    }

    public Pagina<CentroDeTrabalho> pesquisar(FiltroCentros filtro, PedidoDePagina pedido) {
        return centros.pesquisar(filtro, pedido);
    }

    public CentroDeTrabalho porId(UUID id) {
        return centros.buscarPorId(id).orElseThrow(() -> new CentroDeTrabalhoNaoEncontradoException(id));
    }
}
