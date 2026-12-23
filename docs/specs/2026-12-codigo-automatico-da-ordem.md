# Spec: Código automático da ordem de produção

- **Status**: Implementada (aprovada em 2026-12-23)
- **Data**: 2026-12-23
- **Issue**: [#222](https://github.com/Krsoliveira/pcp-inteligente-producao/issues/222)
- **ADRs relacionados**: [0024](../adr/0024-tipo-de-ordem-conversao.md) (tipo Conversão), [0034](../adr/0034-bloqueio-otimista-na-edicao.md) (edição concorrente), [0042](../adr/0042-codigo-automatico-da-ordem.md) (esta decisão)
- **Risco**: Alto (migração de banco e contrato público da API)

## Problema

Quem cria a ordem digita o código. Isso gera códigos fora de padrão, erro de "código já utilizado" e a necessidade de descobrir qual é o próximo número. Com milhares de ordens, o código precisa ser gerado pelo sistema e dizer de que tipo a ordem é.

## Quem usa e o que pode fazer

| Permissão | Pode |
|---|---|
| `ORDEM_CRIAR` | Criar a ordem; o código vem pronto |
| `TIPO_ORDEM_GERENCIAR` | Definir a sigla do tipo |

Nenhuma permissão nova.

## Regras de negócio

- **RN-01** O código gerado é `SIGLA-NNNNNN`: a sigla do tipo e um número de seis dígitos com zeros à esquerda. Depois de 999999, o número cresce para sete dígitos.
- **RN-02** Cada sigla tem a própria sequência, que começa em 1 e não reinicia por ano.
- **RN-03** A sigla tem de 2 a 4 letras de A a Z, é guardada em maiúsculas e não se repete entre tipos.
- **RN-04** Ordem sem tipo, ou de um tipo ainda sem sigla, usa a sigla reservada `OP`, que nenhum tipo pode ter. (P1)
- **RN-05** A sigla só pode ser trocada enquanto o tipo não tem ordens. Tipo **sem** sigla pode recebê-la a qualquer momento. (P2)
- **RN-06** O tipo de sistema Conversão recebe a sigla fixa `CNV`.
- **RN-07** Duas criações simultâneas nunca recebem o mesmo número. Se a criação falha, o número não é gasto.
- **RN-08** Se o próximo código já existe (digitado no passado), o sistema pula para o seguinte.
- **RN-09** As ordens existentes mantêm o código.
- **RN-10** `codigo` no `POST` passa a ser opcional e obsoleto. Se vier preenchido, é respeitado como hoje, inclusive com 409 se já existir; em branco, vale como ausente. (P3)
- **RN-11** A trilha registra a sigla na criação e na alteração do tipo.

## Critérios de aceite

- **CA-01** (RN-01, RN-02) Dado um tipo com sigla `PRD`, quando crio duas ordens sem código, então recebem `PRD-000001` e `PRD-000002`.
- **CA-02** (RN-02) Dados os tipos `PRD` e `RET`, quando crio uma ordem de cada, então as duas recebem o número 000001.
- **CA-03** (RN-07) Dadas 10 criações simultâneas do mesmo tipo, então os códigos são 10 números seguidos, sem repetição nem erro.
- **CA-04** (RN-07) Dada uma criação que falha depois de gerar o número, quando crio outra ordem, então ela recebe esse mesmo número.
- **CA-05** (RN-04) Dada uma ordem sem tipo, ou de um tipo sem sigla, então o código começa com `OP-`.
- **CA-06** (RN-03, RN-04) Dada uma sigla com formato inválido, então recebo 400; dada a sigla `OP`, 422; dada uma sigla já usada, 409.
- **CA-07** (RN-05) Dado um tipo com sigla e com ordens, quando troco a sigla, então recebo 422 e nada muda; dado um tipo com ordens e sem sigla, quando a informo, então é aceita.
- **CA-08** (RN-05) Dadas a troca da sigla e a criação da primeira ordem ao mesmo tempo, então a ordem nunca fica com uma sigla diferente da do tipo.
- **CA-09** (RN-08) Dada uma ordem antiga `PRD-000001`, quando crio a primeira ordem automática de `PRD`, então ela recebe `PRD-000002`.
- **CA-10** (RN-09, RN-06) Dado um banco com ordens e tipos, quando a V24 roda, então os códigos não mudam, a Conversão tem `CNV` e os demais tipos ficam sem sigla.
- **CA-11** (RN-10) Dado um `POST` com `codigo`, então a ordem usa o código enviado; repetido, recebo 409.
- **CA-12** (RN-11) Dada a alteração da sigla, então a trilha mostra o valor antes e depois.
- **CA-13** (RN-01) Na tela de nova ordem não há campo de código, e o código gerado aparece depois de criar.
- **CA-14** (RN-03, RN-05) Na tela de tipos, a sigla é obrigatória em tipo novo e aparece bloqueada, com o motivo, quando não pode mudar.

## Contrato e dados

- **Ordem:** `codigo` deixa de ser obrigatório no `POST` e é marcado como obsoleto. A resposta não muda.
- **Tipo de ordem:** `sigla` opcional no `POST` e no `PUT` (ausente no `PUT` mantém a atual); na resposta, `sigla` (pode ser nula) e `siglaEditavel`.
- **Migração V24:** coluna `tipo_ordem.sigla`, nula e única; `CNV` na Conversão; tabela `sequencia_codigo_ordem` (`sigla`, `ultimo_numero`).
- **Geração:** o número é somado e lido em um único comando, na mesma transação da ordem. A linha da sigla fica bloqueada até o fim, o que evita repetição e buracos. Uma `SEQUENCE` do PostgreSQL por tipo exigiria criar objetos no banco a cada cadastro e deixaria buracos.
- **Carga de exemplo:** os quatro tipos ganham sigla; as ordens do CSV mantêm o código.
- **Não muda:** pesquisa, relatórios e tamanho do código (30 caracteres).

## Fora de escopo

- Renumerar ordens antigas, reiniciar a sequência por ano ou configurar o formato.
- Código automático de materiais e lotes.
- Remover `codigo` do `POST` (só em uma futura `/v2`).

## Perguntas em aberto

| # | Pergunta | Dono | Resposta (data) |
|---|---|---|---|
| P1 | Que código recebe a ordem sem tipo, já que o tipo é opcional? | Usuário | Sigla reservada `OP` (2026-12-23) |
| P2 | Como os tipos que já têm ordens ganham sigla? | Usuário | Ficam sem sigla e o gestor a informa uma vez; até lá usam `OP` (2026-12-23) |
| P3 | O que fazer com o `codigo` enviado pela API? | Usuário | Respeitar, como hoje (2026-12-23) |

## Riscos e rollback

- **Criações do mesmo tipo passam a esperar umas pelas outras** durante a transação. É aceitável para criação manual; uma carga em massa sentiria o efeito.
- **Código digitado igual ao gerado, no mesmo instante:** a restrição única do banco impede a repetição. A segunda criação responde 409, como já acontecia com dois códigos digitados iguais.
- **Rollback:** a V24 só acrescenta uma coluna opcional e uma tabela, então a versão anterior roda sobre ela. Fazer backup antes de aplicar em ambiente com dados reais.

## Tarefas

| # | Tarefa (um PR) | Critérios | Status | PR |
|---|---|---|---|---|
| T1 | V24, ADR-0042 e sigla no tipo de ordem (domínio, API, trilha, carga) | CA-06, CA-07, CA-10, CA-12 | Entregue | [#296](https://github.com/Krsoliveira/pcp-inteligente-producao/pull/296) |
| T2 | Geração do código na criação da ordem | CA-01 a CA-05, CA-08, CA-09, CA-11 | Entregue | [#297](https://github.com/Krsoliveira/pcp-inteligente-producao/pull/297) |
| T3 | Telas: sigla nos tipos e nova ordem sem o campo de código | CA-13, CA-14 | Entregue | [#298](https://github.com/Krsoliveira/pcp-inteligente-producao/pull/298) |

## Rastreabilidade

Completada em cada PR.

| Critério | Teste |
|---|---|
| CA-01 | `CodigoDaOrdemTest.formato`, `CriarOrdemProducaoTest.geraCodigoPorSigla` |
| CA-02 | `CriarOrdemProducaoTest.geraCodigoPorSigla` |
| CA-03 | `CodigoDaOrdemApiTest.criacoesSimultaneas` |
| CA-04 | `CodigoDaOrdemApiTest.falhaNaoGastaNumero` |
| CA-05 | `CriarOrdemProducaoTest.siglaReservada` |
| CA-06 | `TipoOrdemTest.Sigla`, `AtualizarTipoOrdemTest.siglaRepetida`, `TipoOrdemConversaoApiTest.siglaInvalida`, `SiglaDoTipoDeOrdemMigracaoTest.bancoRecusaSiglaInvalida` |
| CA-07 | `AtualizarTipoOrdemTest.siglaComOrdens` e `.siglaSemOrdens`, `TipoOrdemConversaoApiTest.siglaDepoisDaOrdem` |
| CA-08 | `CodigoDaOrdemApiTest.trocaDaSiglaContraCriacao` |
| CA-09 | `CriarOrdemProducaoTest.pulaCodigoExistente` |
| CA-10 | `SiglaDoTipoDeOrdemMigracaoTest.preservaOQueExiste`, `TipoOrdemConversaoApiTest.siglaDaConversao` |
| CA-11 | `CriarOrdemProducaoTest.codigoEnviado`, `CodigoDaOrdemApiTest.codigoEnviado` |
| CA-12 | `AtualizarTipoOrdemTest.siglaNaTrilha` |
| CA-13 | `CriarOrdemDialog.test.tsx` e `OrdensPage.test.tsx` (casos "CA-13") |
| CA-14 | `TiposOrdemPage.test.tsx` (casos "CA-14") |
