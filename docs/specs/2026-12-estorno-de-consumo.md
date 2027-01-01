# Spec: Estorno de consumo de material

- **Status**: Implementada (aprovada em 2026-12-23)
- **Data**: 2026-12-23
- **Issue**: [#224](https://github.com/Krsoliveira/pcp-inteligente-producao/issues/224)
- **ADRs relacionados**: [0011](../adr/0011-rastreabilidade-e-auditoria.md) (genealogia e trilha), [0020](../adr/0020-controle-de-acesso-por-perfil.md) (permissões), [0025](../adr/0025-item-adicionado-ao-consumo.md) (item não planejado), [0026](../adr/0026-lancamento-de-consumo-por-ordem.md) (lançamento por ordem), [0041](../adr/0041-estorno-de-consumo.md) (esta decisão)
- **Risco**: Alto (mexe em saldo de estoque, genealogia e autorização)

## Problema

O consumo é registrado uma única vez. Se o operador lança a quantidade ou o lote errado, o saldo do lote fica errado, a genealogia aponta para o lote errado e a linha não pode ser relançada. O ADR-0011 já previa a correção por um estorno explícito, que ainda não existe.

## Quem usa e o que pode fazer

| Permissão | Pode |
|---|---|
| `CONSUMO_ESTORNAR` (nova, área Consumos) | Estornar um consumo registrado, inclusive o que a própria pessoa lançou |
| `CONSUMO_REGISTRAR` | Relançar a linha estornada; sozinha, não estorna |

O Administrador já nasce com a permissão nova. Os demais perfis só a recebem se um gestor a marcar, como no ADR-0025.

## Regras de negócio

- **RN-01** Só se estorna consumo registrado, de ordem **em produção**. (P1)
- **RN-02** O estorno é da linha inteira: devolve a cada lote exatamente o que saiu dele para aquele consumo. Não há estorno parcial.
- **RN-03** Lote `CONSUMIDO` que recebe saldo volta a `DISPONIVEL`. Lote `BLOQUEADO` ou `VENCIDO` recebe o saldo e **mantém** o status.
- **RN-04** O saldo nunca passa da quantidade inicial do lote. Se passaria, o estorno é recusado inteiro.
- **RN-05** A linha da lista técnica volta a pendente: sem quantidade consumida, justificativa nem responsável. Pode ser relançada, com os mesmos lotes ou outros, e a ordem não conclui enquanto ela estiver pendente.
- **RN-06** O item não planejado (ADR-0025) sai da ordem ao ser estornado e pode ser adicionado de novo. (P2)
- **RN-07** O motivo do estorno é obrigatório, com até 500 caracteres. (P3)
- **RN-08** A trilha registra quem, quando e o motivo: `CONSUMO_ESTORNADO` na ordem (material, quantidade, justificativa anterior e lotes) e `LOTE_ESTORNADO` em cada lote (saldo e status, antes e depois).
- **RN-09** Tudo ou nada: linha, saldos, genealogia e eventos mudam na mesma transação.
- **RN-10** Dois estornos simultâneos do mesmo consumo devolvem o saldo uma vez só; o segundo é recusado.
- **RN-11** A genealogia mostra só os usos vigentes. O uso estornado fica na trilha de auditoria. (P4)

Consumo registrado como zero também pode ser estornado; não há lote a devolver.

## Critérios de aceite

- **CA-01** (RN-02, RN-05) Dado um consumo de 80 kg do lote L, quando estorno, então o saldo de L sobe 80 kg e a linha volta a pendente.
- **CA-02** (RN-02) Dado um consumo de dois lotes, quando estorno, então cada lote recebe a própria quantidade.
- **CA-03** (RN-03) Dado um lote zerado e `CONSUMIDO`, quando estorno, então ele volta a `DISPONIVEL`; dado um lote `BLOQUEADO`, então continua `BLOQUEADO`, com o saldo devolvido.
- **CA-04** (RN-05) Dado um consumo estornado, quando relanço com o **mesmo lote**, então o registro é aceito.
- **CA-05** (RN-05) Dada uma ordem com linha estornada, quando tento concluir, então recebo 422.
- **CA-06** (RN-06) Dado um item não planejado, quando estorno, então ele sai da lista de consumos e posso adicioná-lo de novo.
- **CA-07** (RN-01) Dada uma linha pendente ou uma ordem concluída ou cancelada, quando estorno, então recebo 422 e nada muda.
- **CA-08** (RN-01) Dado um consumo de outra ordem ou inexistente, quando estorno, então recebo 404.
- **CA-09** (RN-07) Dado um motivo vazio ou com mais de 500 caracteres, quando estorno, então recebo 400.
- **CA-10** (RN-08) Dado um estorno, quando abro o histórico da ordem e do lote, então vejo quem, quando, o motivo e o saldo antes e depois.
- **CA-11** (RN-09) Dada uma falha no último lote, quando estorno, então nenhum saldo muda (banco real).
- **CA-12** (RN-10) Dados dois estornos simultâneos, então um é aceito, o outro recebe 422 e o saldo sobe uma vez só (banco real).
- **CA-13** (permissões) Sem login, 401; sem `CONSUMO_ESTORNAR`, 403, mesmo com `CONSUMO_REGISTRAR`; com ela, 204.
- **CA-14** (RN-11) Dado um lote com uso estornado, quando abro a rastreabilidade, então esse uso não aparece.
- **CA-15** (tela) Dada uma linha registrada, quando clico em "Estornar", então confirmo os lotes que recebem o saldo e informo o motivo. Sem a permissão ou fora de produção, o botão não aparece.

## Contrato e dados

- **Endpoint novo**: `POST /api/v1/ordens-producao/{ordemId}/consumos/{consumoId}/estorno`, com corpo `{ "motivo": "..." }`. Responde **204**, porque a linha do item não planejado deixa de existir. A issue dizia 200.
- **Consulta nova** (acrescentada na T3, em 2026-12-23): `GET /api/v1/ordens-producao/{ordemId}/consumos/{consumoId}/lotes`, com lote, quantidade e status. A tela precisa dela para o CA-15, e nenhuma consulta existente trazia esse dado. Exige `CONSUMO_ESTORNAR`; quem estorna sem acesso ao estoque vê só os lotes daquele consumo.
- **Valores novos**: permissão `CONSUMO_ESTORNAR`; ações de auditoria `CONSUMO_ESTORNADO` e `LOTE_ESTORNADO`.
- **Migração**: nenhuma (decisão P4). As ações e as permissões não têm `CHECK` no banco.
- **O que não muda**: os endpoints e os campos atuais, o registro único do consumo e a trilha imutável.

## Fora de escopo

- Estorno parcial e estorno da ordem inteira de uma vez.
- Reabrir ordem concluída ou estornar o lote que ela gerou.
- Estorno de entrada de nota fiscal e ajuste de inventário.
- Aprovação do estorno por uma segunda pessoa.

## Perguntas respondidas

Respondidas pelo dono do projeto.

| # | Pergunta | Recomendação | Resposta (data) |
|---|---|---|---|
| P1 | Em quais ordens vale o estorno? | Só em produção. Na concluída, o lote gerado já pode ter sido usado, e o rastreio dele mudaria. Na cancelada, o consumo lançado fica como está | Conforme a recomendação (2026-12-23) |
| P2 | O que acontece com o item não planejado? | Sai da ordem. Se ficasse pendente, travaria a conclusão de uma ordem que nem precisava dele | Conforme a recomendação (2026-12-23) |
| P3 | O motivo é obrigatório? | Sim: o estorno muda estoque, e o auditor precisa do porquê | Conforme a recomendação (2026-12-23) |
| P4 | O que fazer com a alocação estornada? | Apagar a linha de `alocacao_lote` e guardar o fato na trilha (ver abaixo) | Conforme a recomendação (2026-12-23) |

**P4 em detalhe.** O banco só aceita uma alocação por consumo e lote, então relançar com o mesmo lote exige tratar a antiga.

| Opção | A favor | Contra |
|---|---|---|
| **A. Apagar e guardar na trilha** (escolhida) | Sem migração; genealogia, saldo e relatórios seguem corretos sem filtro novo | Muda o ADR-0011, que trata a alocação como fato imutável |
| B. Manter e marcar como estornada | O uso desfeito fica na própria tabela | Migração; toda leitura precisa filtrar, e uma esquecida mostra genealogia errada; o código antigo mostraria os estornados como vigentes |

A trilha tem gatilho no banco que impede alterar e apagar, então a opção A não perde a informação.

## Riscos e rollback

| Risco | Tratamento |
|---|---|
| Saldo devolvido em dobro | Bloqueio da ordem antes de ler o consumo, a mesma ordem de bloqueio do registro; CA-12 |
| Estorno junto com a conclusão da ordem | As duas operações bloqueiam a ordem; a segunda vê o status novo |
| Impasse (deadlock) entre ordens que usam os mesmos lotes | O estorno bloqueia os lotes por ordem de id. O registro usa a ordem do pedido, então o risco não some: o PostgreSQL cancela uma das transações e nada fica pela metade |
| Lote venceu entre o lançamento e o relançamento | O relançamento é recusado pela regra de validade atual. **Limitação aceita** nesta versão |
| Uso para esconder perda de material | Permissão própria, motivo e trilha imutável |

**Rollback**: não há migração a desfazer, e os estornos já feitos continuam coerentes. Mas a trilha e os perfis guardam os nomes `CONSUMO_ESTORNADO`, `LOTE_ESTORNADO` e `CONSUMO_ESTORNAR`, que o código antigo não conhece e falharia ao ler. Se já houver uso, retire o endpoint e o botão e **mantenha os valores no código**; reverter o PR inteiro só é seguro antes do primeiro estorno e de marcar a permissão num perfil.

## Tarefas

| # | Tarefa (um PR) | Critérios | Status | PR |
|---|---|---|---|---|
| T1 | Backend, regra: domínio, caso de uso, persistência e ADR-0041 | CA-01 a CA-03, CA-07 a CA-10 (unitários) | Entregue | [#291](https://github.com/Krsoliveira/pcp-inteligente-producao/pull/291) |
| T2 | Backend, API: endpoint, permissão, contrato e testes com PostgreSQL real | CA-01 a CA-14 | Entregue | [#292](https://github.com/Krsoliveira/pcp-inteligente-producao/pull/292) |
| T3 | Backend, API: consulta dos lotes do consumo, para a confirmação da tela | CA-15 (API) | Entregue | [#293](https://github.com/Krsoliveira/pcp-inteligente-producao/pull/293) |
| T4 | Frontend: botão, confirmação com lotes e motivo, rótulos no histórico | CA-15 | Entregue | [#294](https://github.com/Krsoliveira/pcp-inteligente-producao/pull/294) |

## Rastreabilidade

`Unit` é `EstornarConsumoMaterialTest`; `API` é `EstornoDeConsumoApiTest`, com PostgreSQL real.

| Critério | Teste |
|---|---|
| CA-01 | `Unit.linhaVoltaAPendente`, `API.estornaERelanca` |
| CA-02 | `Unit.devolveACadaLote` |
| CA-03 | `Unit.devolveACadaLote`, `Unit.naoLiberaLoteRetido`, `API.estornaERelanca` |
| CA-04 | `API.estornaERelanca` |
| CA-05 | `API.linhaPendente` |
| CA-06 | `API.itemNaoPlanejado` |
| CA-07 | `Unit.linhaPendente`, `Unit.ordemForaDeProducao`, `API.linhaPendente`, `API.ordemConcluida` |
| CA-08 | `Unit.consumoDeOutraOrdem`, `API.naoEncontrado` |
| CA-09 | `Unit.motivoObrigatorio`, `Unit.motivoNoLimite`, `API.motivoInvalido` |
| CA-10 | `Unit.trilhaDeAuditoria`, `API.estornaERelanca` |
| CA-11 | `API.tudoOuNada` |
| CA-12 | `API.estornosSimultaneos` |
| CA-13 | `API.permissoes` |
| CA-14 | `API.rastreabilidade` |
| CA-15 | `EstornarConsumoDialog.test.tsx`, `OrdemDetalhePage.test.tsx` e `HistoricoAuditoria.test.tsx` (testes com `CA-15` no nome), `API.lotesDoConsumo`, `API.permissoesDosLotes` |
