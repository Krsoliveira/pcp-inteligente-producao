-- V29: layouts de colunas para exportar relatórios em PDF (docs/specs/2026-12-exportar-pdf-com-layouts.md, issue #338).
--
-- O layout é pessoal: some junto com o usuário. O nome não se repete por pessoa e relatório, sem diferenciar maiúsculas; o
-- índice começa pelo usuário e por isso serve também à listagem.
--
-- Só cria uma tabela: nenhuma existente muda, e o código anterior a ignora.

CREATE TABLE layout_de_relatorio (
    id          UUID          NOT NULL,
    usuario_id  UUID          NOT NULL,
    relatorio   VARCHAR(30)   NOT NULL,
    nome        VARCHAR(60)   NOT NULL,
    colunas     VARCHAR(40)[] NOT NULL,
    orientacao  VARCHAR(10)   NOT NULL,
    versao      BIGINT        NOT NULL DEFAULT 0,

    CONSTRAINT pk_layout_de_relatorio PRIMARY KEY (id),
    CONSTRAINT fk_layout_de_relatorio_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id) ON DELETE CASCADE,
    CONSTRAINT ck_layout_de_relatorio_colunas CHECK (cardinality(colunas) BETWEEN 1 AND 30)
);

CREATE UNIQUE INDEX uq_layout_de_relatorio_nome ON layout_de_relatorio (usuario_id, relatorio, LOWER(nome));

COMMENT ON TABLE layout_de_relatorio IS 'Colunas e orientação que cada pessoa guardou para exportar um relatório em PDF.';
COMMENT ON COLUMN layout_de_relatorio.colunas IS 'Chaves das colunas, na ordem escolhida. Quem define quais existem é a tela.';
