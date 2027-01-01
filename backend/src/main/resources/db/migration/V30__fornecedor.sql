-- V30: cadastro de fornecedores, ligado à nota e ao lote de compra pelo nome (ADR-0050).
--
-- Carga inicial, sem alterar nenhuma nota nem lote: todo nome já usado entra ativo e sem CNPJ.
-- Grafias diferentes do mesmo nome entram separadas: unir mudaria notas, e essa escolha é do gestor.
--
-- Rollback: antes de voltar o código, ALTER TABLE nota_fiscal_entrada DROP CONSTRAINT fk_nota_fiscal_fornecedor e
-- ALTER TABLE lote DROP CONSTRAINT fk_lote_fornecedor, porque a versão anterior aceita qualquer nome. A tabela e os
-- índices podem ficar. Fazer backup antes de aplicar em ambiente com dados reais.

CREATE TABLE fornecedor (
    id             UUID         NOT NULL,
    nome           VARCHAR(150) NOT NULL,
    cnpj           VARCHAR(14),
    ativo          BOOLEAN      NOT NULL DEFAULT TRUE,
    versao         BIGINT       NOT NULL DEFAULT 0,
    criado_em      TIMESTAMPTZ  NOT NULL,
    atualizado_em  TIMESTAMPTZ  NOT NULL,
    criado_por     VARCHAR(150) NOT NULL,
    atualizado_por VARCHAR(150) NOT NULL,

    CONSTRAINT pk_fornecedor PRIMARY KEY (id),
    CONSTRAINT uq_fornecedor_nome UNIQUE (nome),
    CONSTRAINT uq_fornecedor_cnpj UNIQUE (cnpj)
);

COMMENT ON TABLE fornecedor IS 'Empresas de quem se compra material. Sem dados de contato (spec de fornecedores).';
COMMENT ON COLUMN fornecedor.cnpj IS 'Opcional, só os 14 caracteres, sem pontuação. Pode ter letras.';

INSERT INTO fornecedor (id, nome, ativo, criado_em, atualizado_em, criado_por, atualizado_por)
SELECT gen_random_uuid(), nome, TRUE, now(), now(), 'sistema:migracao-v30', 'sistema:migracao-v30'
FROM (
    SELECT fornecedor FROM nota_fiscal_entrada
    UNION
    SELECT fornecedor FROM lote WHERE fornecedor IS NOT NULL
) AS nomes (nome);

-- Os índices que já existem usam LOWER ou COALESCE e não servem à troca de nome em cascata.
CREATE INDEX idx_nota_fiscal_fornecedor ON nota_fiscal_entrada (fornecedor);
CREATE INDEX idx_lote_fornecedor ON lote (fornecedor) WHERE fornecedor IS NOT NULL;

-- Trocar o nome do fornecedor troca o das notas e dos lotes dele.
ALTER TABLE nota_fiscal_entrada
    ADD CONSTRAINT fk_nota_fiscal_fornecedor FOREIGN KEY (fornecedor)
        REFERENCES fornecedor (nome) ON UPDATE CASCADE;
ALTER TABLE lote
    ADD CONSTRAINT fk_lote_fornecedor FOREIGN KEY (fornecedor)
        REFERENCES fornecedor (nome) ON UPDATE CASCADE;
