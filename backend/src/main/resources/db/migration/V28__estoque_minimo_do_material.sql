-- V28: estoque mínimo por material (docs/specs/2026-12-estoque-minimo.md, issue #230).
--
-- estoque_minimo é opcional: nulo significa "sem mínimo". A tela devolve a versão que leu; se o mínimo já mudou, a API
-- responde 409 em vez de apagar a alteração de outra pessoa (ADR-0034).
--
-- Só acrescenta colunas: os materiais existentes ficam sem mínimo e na versão 0, e o código anterior continua funcionando
-- com elas no banco.

ALTER TABLE material
    ADD COLUMN estoque_minimo NUMERIC(12, 4),
    ADD COLUMN versao BIGINT NOT NULL DEFAULT 0,
    ADD CONSTRAINT ck_material_estoque_minimo CHECK (estoque_minimo > 0);
