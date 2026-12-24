package com.krsoliveira.pcp.infrastructure.persistence;

import com.krsoliveira.pcp.domain.layout.LayoutDeRelatorio;
import com.krsoliveira.pcp.domain.layout.OrientacaoDaPagina;
import com.krsoliveira.pcp.domain.layout.RelatorioExportavel;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.List;
import java.util.UUID;

/** Espelho da tabela {@code layout_de_relatorio} para o JPA/Hibernate. */
@Entity
@Table(name = "layout_de_relatorio")
public class LayoutDeRelatorioJpaEntity {

    @Id
    private UUID id;

    @Column(name = "usuario_id", nullable = false, updatable = false)
    private UUID usuarioId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 30)
    private RelatorioExportavel relatorio;

    @Column(nullable = false, length = 60)
    private String nome;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(nullable = false, length = 40)
    private List<String> colunas;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private OrientacaoDaPagina orientacao;

    /** Conferida no caso de uso, com o usuário travado (ADR-0034); por isso não é o @Version do JPA. */
    @Column(nullable = false)
    private long versao;

    protected LayoutDeRelatorioJpaEntity() {}

    public static LayoutDeRelatorioJpaEntity deDominio(LayoutDeRelatorio layout) {
        LayoutDeRelatorioJpaEntity entity = new LayoutDeRelatorioJpaEntity();
        entity.id = layout.id();
        entity.usuarioId = layout.usuarioId();
        entity.relatorio = layout.relatorio();
        entity.nome = layout.nome();
        entity.colunas = layout.colunas();
        entity.orientacao = layout.orientacao();
        entity.versao = layout.versao();
        return entity;
    }

    public LayoutDeRelatorio paraDominio() {
        return new LayoutDeRelatorio(id, usuarioId, relatorio, nome, colunas, orientacao, versao);
    }
}
