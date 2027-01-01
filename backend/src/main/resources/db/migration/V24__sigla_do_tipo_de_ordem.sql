-- ADR-0042: o código da ordem passa a ser gerado a partir da sigla do tipo e de uma sequência por sigla.
--   tipo_ordem.sigla        : início do código (PRD-000001); nula enquanto o gestor não a definir.
--   sequencia_codigo_ordem  : último número usado por sigla, somado na mesma transação que cria a ordem.
--
-- Os códigos das ordens existentes não mudam. Só o tipo de sistema Conversão recebe sigla aqui.
--
-- Rollback: a versão anterior da aplicação ignora a coluna e a tabela. Para desfazer de vez:
-- DROP TABLE sequencia_codigo_ordem; ALTER TABLE tipo_ordem DROP COLUMN sigla; DROP INDEX idx_ordem_producao_tipo.
-- Fazer backup antes de aplicar em ambiente com dados reais.

ALTER TABLE tipo_ordem ADD COLUMN sigla VARCHAR(4);

UPDATE tipo_ordem SET sigla = 'CNV' WHERE conversao;

ALTER TABLE tipo_ordem
    ADD CONSTRAINT uq_tipo_ordem_sigla UNIQUE (sigla),
    ADD CONSTRAINT ck_tipo_ordem_sigla CHECK (sigla ~ '^[A-Z]{2,4}$' AND sigla <> 'OP');

COMMENT ON COLUMN tipo_ordem.sigla IS 'Início do código das ordens do tipo (PRD-000001). Nula: as ordens usam a sigla reservada OP.';

CREATE TABLE sequencia_codigo_ordem (
    sigla          VARCHAR(4) NOT NULL,
    ultimo_numero  BIGINT     NOT NULL,

    CONSTRAINT pk_sequencia_codigo_ordem PRIMARY KEY (sigla),
    CONSTRAINT ck_sequencia_codigo_ordem_numero CHECK (ultimo_numero > 0)
);

COMMENT ON TABLE sequencia_codigo_ordem IS 'Último número de ordem usado por sigla.';

-- Responde "este tipo já tem ordens?" sem varrer a tabela de ordens.
CREATE INDEX idx_ordem_producao_tipo ON ordem_producao (tipo_ordem_id);
