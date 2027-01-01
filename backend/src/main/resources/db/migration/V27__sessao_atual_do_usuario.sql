-- V27: a sessão atual de cada usuário (ADR-0046).
--
-- Nula até o primeiro login depois desta versão: os tokens emitidos antes, que não têm sessão, valem até vencer ou até
-- o próximo login da conta. Coluna nula e sem valor padrão: o PostgreSQL não regrava a tabela.
--
-- Rollback: basta voltar o código. A versão anterior ignora a coluna, que pode ficar.

ALTER TABLE usuario ADD COLUMN sessao_atual UUID;

COMMENT ON COLUMN usuario.sessao_atual IS 'Identificador da única sessão aceita da conta; o login mais recente o troca.';
