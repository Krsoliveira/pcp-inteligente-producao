-- V25: número de versão na ordem de produção, que passa a ser editável em planejamento (ADR-0034).
--
-- A tela devolve a versão que leu; se a ordem já mudou, a API responde 409 em vez de apagar a alteração de outra pessoa.
--
-- Só acrescenta uma coluna: as ordens existentes começam na versão 0, e o código anterior continua funcionando com ela
-- no banco (rollback é só voltar o código).

ALTER TABLE ordem_producao ADD COLUMN versao BIGINT NOT NULL DEFAULT 0;
