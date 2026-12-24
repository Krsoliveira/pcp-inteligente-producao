package com.krsoliveira.pcp.infrastructure.persistence;

import com.krsoliveira.pcp.domain.auditoria.Assinatura;
import com.krsoliveira.pcp.domain.ordem.OrdemProducao;
import com.krsoliveira.pcp.domain.ordem.StatusOrdemProducao;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Espelho da tabela {@code ordem_producao} para o JPA/Hibernate.
 *
 * É uma classe DIFERENTE da entidade de domínio de propósito: aqui vivem as
 * anotações de persistência; lá vivem as regras de negócio. A conversão entre
 * as duas acontece em {@link #deDominio} e {@link #paraDominio}.
 *
 * Fase 5a (ADR-0007): campo {@code produto} removido; {@code materialId} e
 * {@code listaTecnicaId} adicionados como FKs.
 */
@Entity
@Table(name = "ordem_producao")
public class OrdemProducaoJpaEntity {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true, length = 30)
    private String codigo;

    @Column(name = "material_id", nullable = false)
    private UUID materialId;

    @Column(name = "lista_tecnica_id", nullable = false)
    private UUID listaTecnicaId;

    @Column(name = "tipo_ordem_id")
    private UUID tipoOrdemId;

    @Column(name = "centro_de_trabalho", nullable = false, length = 60)
    private String centroDeTrabalho;

    @Column(nullable = false)
    private int quantidade;

    @Column(name = "quantidade_produzida")
    private BigDecimal quantidadeProduzida;

    @Column(name = "inicio_planejado", nullable = false)
    private LocalDate inicioPlanejado;

    @Column(name = "fim_planejado", nullable = false)
    private LocalDate fimPlanejado;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusOrdemProducao status;

    @Column(name = "criada_em", nullable = false)
    private Instant criadaEm;

    @Column(name = "atualizada_em", nullable = false)
    private Instant atualizadaEm;

    @Column(name = "criada_por", nullable = false, length = 150)
    private String criadaPor;

    @Column(name = "atualizada_por", nullable = false, length = 150)
    private String atualizadaPor;

    @Column(nullable = false)
    private long versao;

    /** Exigido pelo JPA; não usar diretamente. */
    protected OrdemProducaoJpaEntity() {}

    public static OrdemProducaoJpaEntity deDominio(OrdemProducao ordem) {
        OrdemProducaoJpaEntity entity = new OrdemProducaoJpaEntity();
        entity.id = ordem.getId();
        entity.codigo = ordem.getCodigo();
        entity.materialId = ordem.getMaterialId();
        entity.listaTecnicaId = ordem.getListaTecnicaId();
        entity.tipoOrdemId = ordem.getTipoOrdemId();
        entity.centroDeTrabalho = ordem.getCentroDeTrabalho();
        entity.quantidade = ordem.getQuantidade();
        entity.quantidadeProduzida = ordem.getQuantidadeProduzida();
        entity.inicioPlanejado = ordem.getInicioPlanejado();
        entity.fimPlanejado = ordem.getFimPlanejado();
        entity.status = ordem.getStatus();
        Assinatura a = ordem.getAssinatura();
        entity.criadaEm = a.criadoEm();
        entity.atualizadaEm = a.alteradoEm();
        entity.criadaPor = a.criadoPor();
        entity.atualizadaPor = a.alteradoPor();
        entity.versao = ordem.getVersao();
        return entity;
    }

    public OrdemProducao paraDominio() {
        return OrdemProducao.reconstituir(
                id,
                codigo,
                materialId,
                listaTecnicaId,
                tipoOrdemId,
                centroDeTrabalho,
                quantidade,
                quantidadeProduzida,
                inicioPlanejado,
                fimPlanejado,
                status,
                new Assinatura(criadaPor, criadaEm, atualizadaPor, atualizadaEm),
                versao);
    }
}
