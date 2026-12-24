# Spec: Estoque mínimo por material

- **Status**: Implementada; aprovada em 2026-12-24
- **Data**: 2026-12-24
- **Issue**: [#230](https://github.com/Krsoliveira/pcp-inteligente-producao/issues/230)
- **ADRs relacionados**: [0012](../adr/0012-suprimentos-nota-fiscal-estoque.md) (saldo calculado dos lotes), [0020](../adr/0020-controle-de-acesso-por-perfil.md) (permissões), [0034](../adr/0034-bloqueio-otimista-na-edicao.md) (edição concorrente)
- **Risco**: Alto (migração de banco e permissão nova)

## Problema

A tela de estoque só avisa quando uma matéria-prima chega a zero, tarde demais para comprar ou produzir. O sistema não sabe qual quantidade cada material precisa ter, porque isso não é cadastrado em lugar nenhum.

## Quem usa e o que pode fazer

| Permissão | Pode |
|---|---|
| `MATERIAL_DEFINIR_ESTOQUE_MINIMO` (nova) | Definir, mudar e remover o mínimo de um material |
| `ESTOQUE_VISUALIZAR` | Ver o mínimo, o aviso e o filtro "Abaixo do mínimo" |

A permissão nova nasce só no Administrador, como manda o ADR-0020. Na tela, definir o mínimo exige também `ESTOQUE_VISUALIZAR`, porque a ação fica no estoque do material.

## Regras de negócio

- **RN-01** O mínimo é opcional e vale para qualquer tipo de material. Todo material começa sem mínimo. (P1)
- **RN-02** O mínimo é maior que zero, tem até 8 dígitos inteiros e 4 decimais e usa a unidade do material. Para não ter mínimo, a pessoa o remove; zero é recusado.
- **RN-03** Um material está abaixo do mínimo quando o saldo disponível é menor que o mínimo. Saldo igual ao mínimo não está abaixo. (P2)
- **RN-04** Saldo bloqueado ou vencido não conta como saldo, mas continua visível. Quando existe, a tela do material avisa quanto está indisponível e que essa quantidade não entra na comparação. (P2)
- **RN-05** Material sem mínimo nunca está abaixo do mínimo, mesmo com saldo zero.
- **RN-06** O servidor decide quem está abaixo do mínimo. Aviso, filtro e lista usam a mesma regra e por isso têm o mesmo total.
- **RN-07** Duas edições simultâneas não se sobrepõem: a segunda recebe 409 (ADR-0034).
- **RN-08** A trilha registra a mudança do mínimo (de → para), inclusive a primeira definição e a remoção. Salvar o mesmo valor não gera evento.
- **RN-09** O mínimo só avisa: não bloqueia ordem, consumo nem entrada.
- **RN-10** O aviso atual de matéria-prima sem saldo continua como está.

## Critérios de aceite

- **CA-01** (RN-01, RN-02) Dado um material sem mínimo, quando defino 500, então ele passa a ter 500; quando removo, volta a não ter.
- **CA-02** (RN-02) Dado um valor zero, negativo, com 5 casas decimais ou 9 dígitos inteiros, quando salvo, então recebo 400 e nada muda.
- **CA-03** (RN-03) Dado o mínimo de 100, quando o saldo disponível é 99,9999, então o material aparece no filtro; com 100, não aparece.
- **CA-04** (RN-04) Dados o mínimo de 100, 80 disponíveis e 50 bloqueados, então o material está abaixo do mínimo; o mesmo vale com os 50 vencidos.
- **CA-05** (RN-01, RN-05) Dado um material sem nenhum lote, quando ele tem mínimo, então aparece no filtro; sem mínimo, não aparece.
- **CA-06** (RN-06) Dado o filtro ligado, então ele se combina com busca, tipo e paginação, e o total sem outros filtros é igual ao do aviso.
- **CA-07** (RN-07) Dadas duas edições a partir da mesma versão, então a segunda recebe 409 com `EDICAO_CONCORRENTE`, e o primeiro valor é mantido.
- **CA-08** (RN-08) Dado o mínimo de 500, quando mudo para 600, então a trilha mostra 500 → 600 e o responsável; quando salvo 600 de novo, nenhum evento é criado.
- **CA-09** Dado um usuário sem a permissão nova, então recebe 403 na API e não vê a ação, mas vê o mínimo. Dado um material inexistente, então a API responde 404.
- **CA-10** Dado um banco com materiais, quando a V28 roda, então todos continuam iguais e sem mínimo.
- **CA-11** Dado o campo do mínimo, quando digito `1.500,5`, então vale mil e quinhentos e meio; um valor ambíguo é recusado com explicação, nunca trocado em silêncio.
- **CA-12** Dado algum material abaixo do mínimo, então o aviso do estoque mostra quantos são e leva à lista filtrada. Sem nenhum, essa frase não aparece.
- **CA-13** A lista mostra o mínimo e destaca quem está abaixo com texto, e não só com cor. As telas funcionam em 360 px e por teclado.
- **CA-14** Dada a exportação do estoque em CSV, então o arquivo traz o mínimo e respeita o filtro ligado.
- **CA-15** (RN-04) Dado um material com 50 bloqueados ou vencidos, quando abro o estoque dele, então um aviso diz que os 50 não contam como saldo e leva aos lotes; sem saldo indisponível, o aviso não aparece.

## Contrato e dados

O contrato só cresce; nenhum campo muda ou sai.

- **Endpoint novo:** `PUT /api/v1/materiais/{id}/estoque-minimo`, com `quantidade` (nula remove) e `versao` obrigatória. Devolve o material atualizado.
- **`GET /api/v1/materiais`, `/pesquisa` e `/{id}`:** cada material ganha `estoqueMinimo` e `versao`.
- **`GET /api/v1/estoque` e `/pesquisa`:** cada material ganha `estoqueMinimo` (nulo quando não há), `abaixoDoMinimo` e `versaoDoMaterial`, que a tela envia ao salvar.
- **`GET /api/v1/estoque/pesquisa`:** parâmetro opcional `abaixoDoMinimo`.
- **`GET /api/v1/estoque/resumo`:** campo novo `materiaisAbaixoDoMinimo`.
- **Migração V28:** em `material`, as colunas `estoque_minimo NUMERIC(12, 4)`, que aceita nulo e só valores maiores que zero, e `versao BIGINT NOT NULL DEFAULT 0`.
- **Trilha:** usa a entidade `MATERIAL` e a ação `ALTERADO`, que já existem.
- **Não muda:** o cálculo do saldo, o cadastro de material, ordens e consumos.

## Telas

- **Estoque do material:** cartão com o mínimo e, para quem pode, a ação de definir, mudar ou remover. Se houver saldo indisponível, um aviso na própria tela, sem modal: a informação fica sempre à vista e não interrompe quem só está consultando.
- **Resultados do estoque:** coluna "Mínimo", indicação de quem está abaixo e opção "Abaixo do mínimo" ao lado de "Só com saldo". O CSV e o PDF trazem o mínimo.
- **Aviso do estoque:** quantos materiais estão abaixo do mínimo, com link para a lista. (P3)

## Premissas

- O mínimo é um só por material. O sistema não separa estoque por depósito.
- A comparação usa o saldo de agora. O consumo previsto nas ordens abertas não é descontado, porque o sistema não reserva material.
- A unidade do material não pode ser alterada hoje, então o mínimo nunca fica na unidade errada.
- A carga de demonstração ganha mínimo em alguns materiais, com ao menos um abaixo, para o recurso aparecer.

## Fora de escopo

- Definir o mínimo no cadastro do material ou em vários de uma vez.
- Editar descrição, tipo ou unidade do material.
- Estoque máximo, ponto de pedido, prazo de reposição e sugestão de compra.
- Aviso no dashboard ou por e-mail.
- Histórico do material na tela. A mudança fica na trilha e pode ser consultada na auditoria.

## Perguntas em aberto

| # | Pergunta | Dono | Resposta (data) |
|---|---|---|---|
| P1 | O mínimo vale para todos os tipos ou só para matéria-prima? | Usuário | Para todos os tipos, e o campo é opcional (2026-12-24) |
| P2 | O que conta como saldo: só o disponível, ou também o bloqueado? | Usuário | Só o disponível. O indisponível continua visível, com um aviso de que não conta como saldo (2026-12-24) |
| P3 | O aviso fica só na tela de estoque ou também no dashboard? | Usuário | Só no estoque, por enquanto (2026-12-24) |

## Riscos e rollback

- **Muitos avisos:** um mínimo alto demais faz o aviso perder valor. Como todos começam sem mínimo, a adoção é gradual.
- **Desempenho:** o mínimo vem da consulta de materiais que o estoque já faz. Não há consulta nova por material.
- **Rollback:** a versão anterior funciona com as colunas novas, porque uma aceita nulo e a outra tem valor padrão. Antes de voltar o código, desmarcar a permissão nova dos perfis, porque o código antigo não a reconhece. Os mínimos ficam guardados.
- **Backup** antes de aplicar em ambiente com dados reais.

## Tarefas

| # | Tarefa (um PR) | Critérios | Status | PR |
|---|---|---|---|---|
| T1 | V28, regra no material, endpoint, permissão e trilha | CA-01, CA-02, CA-07 a CA-10 (API) | Implementada | [#342](https://github.com/Krsoliveira/pcp-inteligente-producao/pull/342) |
| T2 | Mínimo na consulta, no filtro e no resumo do estoque; carga de demonstração | CA-03 a CA-06 | Implementada | [#344](https://github.com/Krsoliveira/pcp-inteligente-producao/pull/344) |
| T3 | Telas: definir o mínimo, coluna, filtro, aviso e CSV | CA-09 (tela), CA-11 a CA-15 | Implementada | [#345](https://github.com/Krsoliveira/pcp-inteligente-producao/pull/345) |

## Rastreabilidade

Completada em cada PR.

| Critério | Teste |
|---|---|
| CA-01 | `MaterialTest`, `DefinirEstoqueMinimoTest`, `EstoqueMinimoApiTest` |
| CA-02 | `MaterialTest`, `EstoqueMinimoApiTest` |
| CA-03, CA-05 | `MaterialTest`, `ConsultarEstoqueTest`, `EstoqueMinimoApiTest` |
| CA-04, CA-06 | `ConsultarEstoqueTest`, `EstoqueMinimoApiTest` |
| CA-07, CA-08 | `DefinirEstoqueMinimoTest`, `EstoqueMinimoApiTest` |
| CA-09 (API) | `EstoqueMinimoApiTest` |
| CA-09 (tela), CA-15 | `EstoqueMaterialPage.test` |
| CA-10 | `EstoqueMinimoMigracaoTest` |
| CA-11 | `quantidadeDigitada.test`, `EstoqueMaterialPage.test` |
| CA-12 | `AlertaDeEstoque.test` |
| CA-13, CA-14 | `EstoqueResultadosPage.test`; 360 px e teclado conferidos no navegador |
