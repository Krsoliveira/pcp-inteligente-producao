package com.krsoliveira.pcp.infrastructure.persistence;

import com.krsoliveira.pcp.domain.centro.CentroDeTrabalho;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

/** Espelho da tabela {@code centro_de_trabalho} para o JPA/Hibernate. */
@Entity
@Table(name = "centro_de_trabalho")
public class CentroDeTrabalhoJpaEntity {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true, length = 60)
    private String nome;

    @Column(nullable = false)
    private boolean ativo;

    protected CentroDeTrabalhoJpaEntity() {}

    public CentroDeTrabalho paraDominio() {
        return new CentroDeTrabalho(id, nome, ativo);
    }
}
