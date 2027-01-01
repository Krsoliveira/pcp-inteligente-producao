package com.krsoliveira.pcp.infrastructure.persistence;

import com.krsoliveira.pcp.domain.auditoria.Assinatura;
import com.krsoliveira.pcp.domain.ordem.TipoOrdem;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * Espelho da tabela {@code tipo_ordem} para o JPA/Hibernate.
 * Conversão entre domínio e persistência via {@link #deDominio} e {@link #paraDominio}.
 */
@Entity
@Table(name = "tipo_ordem")
public class TipoOrdemJpaEntity {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true, length = 60)
    private String nome;

    @Column(length = 200)
    private String descricao;

    @Column(nullable = false, length = 7)
    private String cor;

    @Column(unique = true, length = 4)
    private String sigla;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    @Column(name = "conversao", nullable = false)
    private boolean conversao;

    @Column(name = "criado_por", nullable = false, length = 150)
    private String criadoPor;

    @Column(name = "atualizado_por", nullable = false, length = 150)
    private String atualizadoPor;

    /** Conferida no caso de uso, sob SELECT ... FOR UPDATE (ADR-0034); por isso não é o @Version do JPA. */
    @Column(nullable = false)
    private long versao;

    protected TipoOrdemJpaEntity() {}

    public static TipoOrdemJpaEntity deDominio(TipoOrdem tipo) {
        TipoOrdemJpaEntity entity = new TipoOrdemJpaEntity();
        entity.id = tipo.getId();
        entity.nome = tipo.getNome();
        entity.descricao = tipo.getDescricao();
        entity.cor = tipo.getCor();
        entity.sigla = tipo.getSigla();
        entity.conversao = tipo.isConversao();
        Assinatura a = tipo.getAssinatura();
        entity.criadoEm = a.criadoEm();
        entity.atualizadoEm = a.alteradoEm();
        entity.criadoPor = a.criadoPor();
        entity.atualizadoPor = a.alteradoPor();
        entity.versao = tipo.getVersao();
        return entity;
    }

    public TipoOrdem paraDominio() {
        return TipoOrdem.reconstituir(
                id,
                nome,
                descricao,
                cor,
                sigla,
                conversao,
                new Assinatura(criadoPor, criadoEm, atualizadoPor, atualizadoEm),
                versao);
    }
}
