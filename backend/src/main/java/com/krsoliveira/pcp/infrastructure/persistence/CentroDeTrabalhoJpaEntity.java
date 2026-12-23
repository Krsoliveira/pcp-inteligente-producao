package com.krsoliveira.pcp.infrastructure.persistence;

import com.krsoliveira.pcp.domain.auditoria.Assinatura;
import com.krsoliveira.pcp.domain.centro.CentroDeTrabalho;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** Espelho da tabela {@code centro_de_trabalho} para o JPA/Hibernate. */
@Entity
@Table(name = "centro_de_trabalho")
public class CentroDeTrabalhoJpaEntity {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true, length = 60)
    private String nome;

    @Column(length = 200)
    private String descricao;

    @Column(nullable = false)
    private boolean ativo;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    @Column(name = "criado_por", nullable = false, length = 150)
    private String criadoPor;

    @Column(name = "atualizado_por", nullable = false, length = 150)
    private String atualizadoPor;

    /** Conferida no caso de uso, sob SELECT ... FOR UPDATE (ADR-0034); por isso não é o @Version do JPA. */
    @Column(nullable = false)
    private long versao;

    protected CentroDeTrabalhoJpaEntity() {}

    public static CentroDeTrabalhoJpaEntity deDominio(CentroDeTrabalho centro) {
        CentroDeTrabalhoJpaEntity entity = new CentroDeTrabalhoJpaEntity();
        entity.id = centro.id();
        entity.nome = centro.nome();
        entity.descricao = centro.descricao();
        entity.ativo = centro.ativo();
        entity.criadoEm = centro.assinatura().criadoEm();
        entity.atualizadoEm = centro.assinatura().alteradoEm();
        entity.criadoPor = centro.assinatura().criadoPor();
        entity.atualizadoPor = centro.assinatura().alteradoPor();
        entity.versao = centro.versao();
        return entity;
    }

    public CentroDeTrabalho paraDominio() {
        return new CentroDeTrabalho(id, nome, descricao, ativo,
                new Assinatura(criadoPor, criadoEm, atualizadoPor, atualizadoEm), versao);
    }
}
