package com.krsoliveira.pcp.infrastructure.persistence;

import com.krsoliveira.pcp.domain.auditoria.Assinatura;
import com.krsoliveira.pcp.domain.fornecedor.Fornecedor;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** Espelho da tabela {@code fornecedor} para o JPA/Hibernate. */
@Entity
@Table(name = "fornecedor")
public class FornecedorJpaEntity {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true, length = 150)
    private String nome;

    @Column(unique = true, length = 14)
    private String cnpj;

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

    protected FornecedorJpaEntity() {}

    public static FornecedorJpaEntity deDominio(Fornecedor fornecedor) {
        FornecedorJpaEntity entity = new FornecedorJpaEntity();
        entity.id = fornecedor.id();
        entity.nome = fornecedor.nome();
        entity.cnpj = fornecedor.cnpj();
        entity.ativo = fornecedor.ativo();
        entity.criadoEm = fornecedor.assinatura().criadoEm();
        entity.atualizadoEm = fornecedor.assinatura().alteradoEm();
        entity.criadoPor = fornecedor.assinatura().criadoPor();
        entity.atualizadoPor = fornecedor.assinatura().alteradoPor();
        entity.versao = fornecedor.versao();
        return entity;
    }

    public Fornecedor paraDominio() {
        return new Fornecedor(id, nome, cnpj, ativo,
                new Assinatura(criadoPor, criadoEm, atualizadoPor, atualizadoEm), versao);
    }
}
