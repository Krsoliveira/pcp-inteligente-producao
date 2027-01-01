# ADR-0041: Estorno de consumo: a alocação é removida e o fato fica na trilha

- **Status**: Aceito
- **Data**: 2026-12-23
- **Complementa**: [ADR-0011](0011-rastreabilidade-e-auditoria.md) e [ADR-0025](0025-item-adicionado-ao-consumo.md)
- **Spec**: [Estorno de consumo de material](../specs/2026-12-estorno-de-consumo.md), com as regras e os critérios

## Contexto

O consumo é registrado uma vez só, e o ADR-0011 deixou a correção para um estorno explícito. Ele também trata a
`AlocacaoLote` como fato imutável, e o banco só aceita uma alocação por consumo e lote. Para relançar o consumo com o
mesmo lote, a alocação antiga precisa sair do caminho.

## Decisão

O estorno **remove as alocações** do consumo, devolve o saldo aos lotes e grava os eventos `CONSUMO_ESTORNADO` e
`LOTE_ESTORNADO` na trilha, que o banco não deixa alterar nem apagar. A alocação passa a representar o uso
**vigente**; o que foi desfeito é lido na trilha.

Muda um ponto do ADR-0011: a alocação continua sem ser alterada, mas deixa de existir quando o consumo é estornado.

- Só em ordem em produção, com motivo e com a permissão própria `CONSUMO_ESTORNAR`.
- A linha da lista técnica volta a pendente; a do item não planejado é removida.
- A ordem é bloqueada antes da leitura do consumo, como no registro, e os lotes são bloqueados por ordem de id.

### Contrato da API: ações e permissões são listas extensíveis

Uma ação nova na trilha ou uma permissão nova quebraria o contrato, porque as respostas prometiam uma lista fechada de
valores. Nas respostas, as duas passam a `x-extensible-enum`: a lista pode crescer, e **quem usa a API precisa aceitar um
valor que ainda não conhece**. Na entrada, a lista continua fechada, e as demais listas da API não mudam.

A troca é, ela mesma, uma quebra para o oasdiff. As seis operações afetadas estão em
[`oasdiff-excecoes.md`](../api/oasdiff-excecoes.md), que vale só para esta transição.

## Alternativas consideradas

| Alternativa | Por que foi descartada |
|---|---|
| Manter a alocação, marcada como estornada | Exige migração e um filtro em toda leitura; um esquecido mostraria genealogia errada |
| Lançamento negativo (contrapartida) | Quebra `CHECK (quantidade > 0)` e a unicidade por consumo e lote, e toda leitura teria de somar |
| Rebaixar a regra do oasdiff para aviso | Deixaria qualquer lista da API crescer sem barreira, inclusive as de status |
| Permitir sobrescrever o consumo | Perde o que foi desfeito e por quê |

## Consequências

- **Positivas**: sem migração; saldo, genealogia e relatórios seguem corretos sem mudança.
- **Negativas / riscos**:
  - O uso estornado só aparece na trilha, para quem tem `AUDITORIA_VISUALIZAR`.
  - Um lote que venceu depois do lançamento não pode ser usado no relançamento.
  - Registro e estorno de ordens diferentes, com os mesmos lotes em ordem inversa, ainda podem causar impasse; o
    PostgreSQL cancela uma das transações.
- **Rollback**: depois do primeiro uso, os valores novos dos enums precisam continuar no código, porque a trilha e os
  perfis os guardam e o código antigo falharia ao ler. Retira-se só o endpoint.
