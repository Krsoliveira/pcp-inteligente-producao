INSERT INTO fornecedor (id, nome, ativo, criado_em, atualizado_em, criado_por, atualizado_por)
SELECT gen_random_uuid(), nome, TRUE, now(), now(), 'teste', 'teste'
FROM (VALUES ('Fornecedor'), ('F'), ('Aços Brasil'), ('Aços Brasil Ltda'), ('Aços do Sul'), ('Metais Sul')) AS nomes (nome)
ON CONFLICT (nome) DO NOTHING;
