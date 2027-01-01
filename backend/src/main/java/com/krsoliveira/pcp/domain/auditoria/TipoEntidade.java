package com.krsoliveira.pcp.domain.auditoria;

/** Entidades que geram eventos na trilha de auditoria. */
public enum TipoEntidade {
    MATERIAL,
    LISTA_TECNICA,
    ORDEM_PRODUCAO,
    LOTE,
    TIPO_ORDEM,
    USUARIO,
    NOTA_FISCAL,
    /** Perfil de acesso (ADR-0020). */
    PERFIL_ACESSO,
    /** Centro de trabalho (ADR-0043). */
    CENTRO_DE_TRABALHO,
    /** Fornecedor (ADR-0050). */
    FORNECEDOR
}
