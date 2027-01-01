# ADR-0043: Centro de trabalho cadastrado e ligado à ordem pelo nome

- **Status**: Aceito
- **Data**: 2026-12-23
- **Complementa**: [ADR-0022](0022-dashboard-acionavel.md) e [ADR-0034](0034-bloqueio-otimista-na-edicao.md)
- **Spec**: [Cadastro de centros de trabalho](../specs/2026-12-centros-de-trabalho.md), com as regras e os critérios

## Contexto

O centro de trabalho é um texto na ordem, e a API aceita qualquer valor. Ele passa a ser um cadastro, com nome, situação e
permissões próprias. O nome já é usado pela ordem, pela resposta da API, pelo filtro de ordens e pelo gráfico de atrasos,
e o contrato só pode crescer.

## Decisão

A ordem continua guardando o **nome** do centro, agora com chave estrangeira para `centro_de_trabalho.nome` e
`ON UPDATE CASCADE`. O centro tem `id` próprio, usado nos endpoints do cadastro.

- **Renomear** vale para todas as ordens do centro: o banco propaga o nome na mesma transação. A trilha guarda o nome de
  cada época.
- **Ordem nova só aceita centro cadastrado e ativo** (422). Ao editar, a ordem pode manter o que já tem, mesmo desativado.
- **Corrida:** a criação lê o centro com `FOR SHARE`. Várias ordens usam o mesmo centro ao mesmo tempo, e quem quer
  desativá-lo ou renomeá-lo espera.
- **Carga inicial (V26):** os oito centros que as telas ofereciam e os nomes já usados nas ordens. Nenhuma ordem muda.

- **Permissões:** quatro próprias (`CENTRO_VISUALIZAR`, `CENTRO_CADASTRAR`, `CENTRO_EDITAR`, `CENTRO_DESATIVAR`), só no
  Administrador de início. Quem tem `ORDEM_CRIAR` ou `ORDEM_EDITAR` também consulta os centros, para escolher um.
- **Trilha:** os eventos usam a entidade nova `CENTRO_DE_TRABALHO`. Um valor novo em uma lista fechada de resposta quebra
  o contrato, então `tipoEntidade` passa a `x-extensible-enum` na resposta, como as ações no
  [ADR-0041](0041-estorno-de-consumo.md). No filtro da consulta, a lista continua fechada.

## Alternativas consideradas

| Alternativa | Por que foi descartada |
|---|---|
| Guardar o `id` do centro na ordem | Exige coluna nova, conversão de todas as ordens e mudança de consultas, filtro e respostas. A coluna antiga teria que continuar preenchida para permitir voltar à versão anterior |
| Validar só na aplicação, sem chave estrangeira | Outra porta de entrada gravaria um centro inexistente, e renomear exigiria atualizar as ordens no código |
| Aceitar nome desconhecido e cadastrar sozinho | Erro de digitação viraria centro novo, que é o problema de hoje |

## Consequências

- **Positivas:** dashboard, filtro e campos da API não mudam, e o banco garante que toda ordem aponta para um centro
  existente.
- **Negativas:** renomear regrava as ordens do centro e as bloqueia durante a transação. É raro: 5.000 ordens levaram
  0,2 s em um teste local.
- **Mudança de comportamento:** `POST` e `PUT` de ordens recusam um centro não cadastrado, que antes era aceito.
- **Rollback:** remover `fk_ordem_producao_centro` antes de voltar o código, porque a versão anterior aceita qualquer
  nome. A tabela pode ficar.
