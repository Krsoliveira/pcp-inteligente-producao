# ADR-0044: Vencimento do lote calculado na consulta

- **Status**: Aceito
- **Data**: 2026-12-23
- **Substitui em parte**: [ADR-0007](0007-modelo-material-lista-tecnica-lote.md), na transição para `VENCIDO`
- **Issue**: #310

## Contexto

O ADR-0007 previa um processo agendado que gravaria `VENCIDO` no lote que passasse da validade. Ele nunca existiu: o
lote vencido aparecia como "Disponível" e entrava na contagem do Dashboard. O consumo já o recusava.

## Decisão

O vencimento é **calculado na leitura**: vencido é o lote gravado como `DISPONIVEL` com validade anterior a hoje, no fuso
da fábrica. No dia da validade, o lote ainda está disponível.

- A regra está em `Lote.statusEm`; a pesquisa e a contagem usam a mesma regra em SQL.
- **Bloqueado** continua `BLOQUEADO`, porque o bloqueio foi decisão de alguém. O campo `validadeExpirada` da API avisa
  que a validade passou, e as telas mostram o aviso.
- **Consumido** não muda.
- Lotes já gravados como `VENCIDO` continuam vencidos.

## Alternativas consideradas

| Alternativa | Por que foi descartada |
|---|---|
| Processo diário que grava o status | O status fica errado se o processo não rodar, e com mais de uma instância é preciso evitar execução dupla |
| Bloqueado vencido aparecer como "Vencido" | Esconderia o bloqueio, que alguém decidiu |

## Consequências

- **Positivas**: o status nunca fica atrasado, sem migração nem agendamento.
- **Negativas**: a trilha não registra o dia em que o lote venceu, e mostra o status gravado: o estorno que devolve saldo
  a um lote já vencido aparece nela como `DISPONIVEL`. Quem ler a coluna `status` direto no banco precisa aplicar a regra.
- **Rollback**: reverter o PR. Nada é gravado de forma diferente.
