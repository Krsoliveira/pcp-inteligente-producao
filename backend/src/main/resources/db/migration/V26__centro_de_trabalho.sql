-- V26: cadastro de centros de trabalho, ligado à ordem pelo nome (ADR-0043).
--
-- Carga inicial, sem alterar nenhuma ordem:
--   os oito centros que as telas ofereciam e os demais nomes já usados nas ordens entram ativos;
--   'Não informado', valor que a V3 deu às ordens antigas, entra inativo.
-- Grafias diferentes do mesmo nome entram separadas: unir mudaria ordens, e essa escolha é do gestor.
--
-- Rollback: antes de voltar o código, ALTER TABLE ordem_producao DROP CONSTRAINT fk_ordem_producao_centro, porque a
-- versão anterior aceita qualquer nome. A tabela pode ficar. Fazer backup antes de aplicar em ambiente com dados reais.

CREATE TABLE centro_de_trabalho (
    id             UUID         NOT NULL,
    nome           VARCHAR(60)  NOT NULL,
    descricao      VARCHAR(200),
    ativo          BOOLEAN      NOT NULL DEFAULT TRUE,
    versao         BIGINT       NOT NULL DEFAULT 0,
    criado_em      TIMESTAMPTZ  NOT NULL,
    atualizado_em  TIMESTAMPTZ  NOT NULL,
    criado_por     VARCHAR(150) NOT NULL,
    atualizado_por VARCHAR(150) NOT NULL,

    CONSTRAINT pk_centro_de_trabalho PRIMARY KEY (id),
    CONSTRAINT uq_centro_de_trabalho_nome UNIQUE (nome)
);

COMMENT ON TABLE centro_de_trabalho IS 'Postos e linhas de produção que podem executar uma ordem.';

INSERT INTO centro_de_trabalho (id, nome, ativo, criado_em, atualizado_em, criado_por, atualizado_por)
SELECT gen_random_uuid(), nome, nome <> 'Não informado', now(), now(), 'sistema:migracao-v26', 'sistema:migracao-v26'
FROM (
    VALUES ('Usinagem CNC'), ('Montagem'), ('Soldagem MIG/TIG'), ('Pintura Industrial'),
           ('Inspeção de Qualidade'), ('Fundição Sob Pressão'), ('Estamparia'), ('Tratamento Térmico')
    UNION
    SELECT centro_de_trabalho FROM ordem_producao
) AS centros (nome);

-- Trocar o nome do centro troca o das ordens dele. O índice idx_ordem_producao_centro (V3) já cobre a busca.
ALTER TABLE ordem_producao
    ADD CONSTRAINT fk_ordem_producao_centro FOREIGN KEY (centro_de_trabalho)
        REFERENCES centro_de_trabalho (nome) ON UPDATE CASCADE;
