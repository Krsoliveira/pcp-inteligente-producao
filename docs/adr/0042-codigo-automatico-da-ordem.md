# ADR-0042: Código da ordem gerado pela sigla do tipo e por um contador por sigla

- **Status**: Aceito
- **Data**: 2026-12-23
- **Complementa**: [ADR-0024](0024-tipo-de-ordem-conversao.md) e [ADR-0034](0034-bloqueio-otimista-na-edicao.md)
- **Spec**: [Código automático da ordem](../specs/2026-12-codigo-automatico-da-ordem.md), com as regras e os critérios

## Contexto

O código da ordem é digitado. Ele precisa ser gerado pelo sistema, dizer o tipo da ordem e nunca se repetir, mesmo com
criações simultâneas. O tipo é opcional na ordem, já existem tipos com ordens, e o contrato da API só pode crescer.

## Decisão

O código é `SIGLA-NNNNNN` (`PRD-000001`). A sigla fica no tipo de ordem, e o número vem de um **contador por sigla**, na
tabela `sequencia_codigo_ordem`, somado na mesma transação que cria a ordem.

- **Sigla opcional.** Os tipos existentes ficam sem sigla, e o gestor a define uma vez. Ordem sem tipo, ou de tipo sem
  sigla, usa a reservada `OP`, que nenhum tipo pode ter.
- **Sigla presa às ordens.** Depois de definida, ela só muda enquanto o tipo não tem ordens. A conferência acontece com
  o tipo bloqueado; a chave estrangeira faz a criação de uma ordem desse tipo esperar.
- **Regra também no banco.** Unicidade, formato e a reserva de `OP` são restrições da tabela.
- **`codigo` no `POST`** passa a ser opcional e obsoleto. Enviado, continua respeitado.

## Alternativas consideradas

| Alternativa | Por que foi descartada |
|---|---|
| Uma `SEQUENCE` do PostgreSQL por tipo | Exige criar objeto no banco a cada tipo cadastrado e deixa buraco quando a criação falha |
| Maior código existente mais um | Duas criações simultâneas leem o mesmo número |
| Tornar o tipo obrigatório na ordem | Quebra o contrato da API |
| Deduzir a sigla dos tipos existentes na migração | Sigla errada ficaria presa às ordens que já existem |

## Consequências

- **Positivas:** código padronizado, sem repetição e sem buracos; a migração só acrescenta, então a versão anterior da
  aplicação continua funcionando.
- **Negativas:** criações com a mesma sigla esperam umas pelas outras até o fim da transação. Uma carga em massa
  sentiria o efeito.
- Até o gestor definir as siglas, as ordens novas dos tipos antigos saem com `OP`.
