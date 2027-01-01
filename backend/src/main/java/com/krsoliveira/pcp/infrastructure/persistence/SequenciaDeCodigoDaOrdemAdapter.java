package com.krsoliveira.pcp.infrastructure.persistence;

import com.krsoliveira.pcp.domain.ordem.SequenciaDeCodigoDaOrdem;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** ADAPTADOR: soma e lê o contador em um comando só; o PostgreSQL bloqueia a linha da sigla até o fim da transação. */
@Repository
public class SequenciaDeCodigoDaOrdemAdapter implements SequenciaDeCodigoDaOrdem {

    private static final String SOMAR_E_LER = """
            INSERT INTO sequencia_codigo_ordem AS s (sigla, ultimo_numero) VALUES (:sigla, 1)
            ON CONFLICT (sigla) DO UPDATE SET ultimo_numero = s.ultimo_numero + 1
            RETURNING ultimo_numero
            """;

    private final JdbcClient jdbc;

    public SequenciaDeCodigoDaOrdemAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public long proximoNumero(String sigla) {
        return jdbc.sql(SOMAR_E_LER).param("sigla", sigla).query(Long.class).single();
    }
}
