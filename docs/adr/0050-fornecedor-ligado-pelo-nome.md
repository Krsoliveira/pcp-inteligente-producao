# ADR-0050: Fornecedor cadastrado e ligado à nota e ao lote pelo nome

- **Status**: Aceito
- **Data**: 2026-12-24
- **Complementa**: [ADR-0012](0012-suprimentos-nota-fiscal-estoque.md) e [ADR-0043](0043-centro-de-trabalho-ligado-pelo-nome.md)
- **Substitui em parte**: [ADR-0010](0010-entrada-de-material-por-compra.md), que deixou o fornecedor como texto
- **Spec**: [Cadastro de fornecedores](../specs/2026-12-cadastro-de-fornecedores.md), com as regras e os critérios

## Contexto

O fornecedor é um texto na nota fiscal e no lote, e a API aceita qualquer valor. Grafias diferentes viram fornecedores
diferentes: a busca de um recall perde lotes, e a mesma nota entra duas vezes. A duplicidade de nota e a de lote já são
índices sobre o nome, e o contrato da API só pode crescer.

## Decisão

A nota e o lote continuam guardando o **nome** do fornecedor, agora com chave estrangeira para `fornecedor.nome` e
`ON UPDATE CASCADE`, como os centros de trabalho.

- **Nota nova só aceita fornecedor cadastrado e ativo** (422). O nome precisa ser idêntico ao do cadastro.
- **Corrida:** o lançamento lê o fornecedor com `FOR SHARE`. Várias notas usam o mesmo fornecedor ao mesmo tempo, e quem
  quer desativá-lo ou renomeá-lo espera.
- **Renomear** vale para todas as notas e lotes do fornecedor. A trilha guarda o nome de cada época.
- **Carga inicial (V30):** todo nome já usado entra ativo e sem CNPJ. Nenhuma nota e nenhum lote muda.
- **Dados guardados:** nome e CNPJ opcional. Sem contatos nem CPF, por minimização.

## Alternativas consideradas

| Alternativa | Por que foi descartada |
|---|---|
| Guardar o `id` do fornecedor na nota e no lote | Exige coluna nova em duas tabelas, refazer os dois índices de duplicidade e mudar buscas e respostas |
| Manter nas notas antigas o nome da época | A busca por fornecedor deixaria de achar os lotes antigos depois de uma troca, que é o caso do recall |
| Cadastrar sozinho o nome desconhecido | Erro de digitação viraria fornecedor novo, que é o problema de hoje |

## Consequências

- **Positivas:** respostas, buscas, rastreabilidade e etiqueta não mudam, e o banco garante que toda nota aponta para um
  fornecedor existente.
- **Negativas:** renomear regrava e bloqueia as notas e os lotes do fornecedor durante a transação. Em um teste local,
  5 mil notas e 5 mil lotes levaram 0,8 s.
- **Mudança de comportamento:** `POST` de nota fiscal recusa um fornecedor não cadastrado, que antes era aceito.
- **Rollback:** remover `fk_nota_fiscal_fornecedor` e `fk_lote_fornecedor` antes de voltar o código, porque a versão
  anterior aceita qualquer nome. A tabela e os índices podem ficar.
