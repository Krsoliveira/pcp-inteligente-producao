# Spec: Cadastro de fornecedores

- **Status**: Implementada (aprovada em 2026-12-24)
- **Data**: 2026-12-24
- **Issue**: [#227](https://github.com/Krsoliveira/pcp-inteligente-producao/issues/227)
- **ADRs relacionados**: [0010](../adr/0010-entrada-de-material-por-compra.md) (deixou o fornecedor como texto), [0012](../adr/0012-suprimentos-nota-fiscal-estoque.md) (nota e lote de compra), [0020](../adr/0020-controle-de-acesso-por-perfil.md) (permissões), [0034](../adr/0034-bloqueio-otimista-na-edicao.md) (edição concorrente), [0043](../adr/0043-centro-de-trabalho-ligado-pelo-nome.md) (cadastro ligado pelo nome), [0050](../adr/0050-fornecedor-ligado-pelo-nome.md) (fornecedor ligado pelo nome)
- **Risco**: Alto (migração de banco, permissões, regra nova em endpoint público e dados de terceiros)

## Problema

O fornecedor é um texto digitado em cada nota fiscal. "Aços Brasil Ltda" e "Acos Brasil" viram dois fornecedores, o que esconde lotes numa busca por recall e deixa a mesma nota entrar duas vezes, porque a duplicidade é conferida por fornecedor e número.

## Quem usa e o que pode fazer

| Permissão | Pode |
|---|---|
| `FORNECEDOR_VISUALIZAR` (nova) | Abrir a tela de fornecedores e consultar |
| `FORNECEDOR_CADASTRAR` (nova) | Cadastrar um fornecedor |
| `FORNECEDOR_EDITAR` (nova) | Mudar nome e CNPJ |
| `FORNECEDOR_DESATIVAR` (nova) | Desativar e reativar |
| `NOTA_FISCAL_REGISTRAR` | Consultar os fornecedores para escolher um na nota, mesmo sem `FORNECEDOR_VISUALIZAR` |

As quatro permissões nascem só no Administrador, como manda o ADR-0020. Quem só recebe material precisará delas, ou de alguém que cadastre, para lançar a nota de um fornecedor novo.

## Regras de negócio

- **RN-01** O fornecedor tem nome obrigatório (até 150 caracteres, o tamanho atual), CNPJ opcional e situação: ativo ou inativo. Nasce ativo. (P1)
- **RN-02** O nome não se repete entre fornecedores, ativos ou não, sem diferenciar maiúsculas de minúsculas.
- **RN-03** O CNPJ, quando informado, tem dígitos verificadores válidos e não se repete. Aceita o formato numérico e o alfanumérico, com ou sem pontuação, e é gravado só com os 14 caracteres.
- **RN-04** Nota nova só aceita fornecedor cadastrado e ativo. (P3)
- **RN-05** Desativar não mexe em notas nem em lotes: eles continuam mostrando o fornecedor, e o saldo segue disponível para consumo.
- **RN-06** Não há exclusão. Um fornecedor inativo pode ser reativado.
- **RN-07** Mudar o nome vale para todas as notas e lotes do fornecedor, inclusive os antigos. A trilha guarda o nome de cada época. (P2)
- **RN-08** Duas edições simultâneas não se sobrepõem: a segunda recebe 409 (ADR-0034).
- **RN-09** A trilha registra cadastro, alteração (de → para), desativação e reativação.
- **RN-10** A migração cadastra como ativos, sem CNPJ, os nomes que já existem nas notas e nos lotes. Nenhuma nota e nenhum lote muda.

## Critérios de aceite

- **CA-01** (RN-01, RN-02) Dado o fornecedor `Aços Brasil Ltda`, quando cadastro `aços brasil ltda`, então recebo 409; com nome vazio ou acima de 150 caracteres, 400.
- **CA-02** (RN-03) Dado o CNPJ `12.ABC.345/01DE-35`, exemplo da Receita Federal, quando cadastro, então é aceito e gravado como `12ABC34501DE35`; com dígito errado ou outro tamanho, inclusive o de um CPF, recebo 400; repetido, 409.
- **CA-03** (RN-04) Dado um fornecedor cadastrado, quando lanço uma nota, então o escolho na lista, e o detalhe do lote mostra o fornecedor.
- **CA-04** (RN-04) Dado um fornecedor inativo ou não cadastrado, quando lanço a nota pela API, então recebo 422 e nem nota nem lote são gravados; na tela, o inativo não aparece para escolha.
- **CA-05** (RN-05) Dado um fornecedor com lotes, quando o desativo, então os lotes continuam mostrando o nome e podem ser consumidos.
- **CA-06** (RN-04) Dadas a desativação do fornecedor e o lançamento de uma nota dele ao mesmo tempo, então ou a nota entra antes, ou é recusada com 422; nunca há erro 500.
- **CA-07** (RN-07) Dado um fornecedor com notas, quando mudo o nome, então notas, lotes, rastreabilidade e busca mostram o nome novo, a trilha mostra o antigo e o novo, e a mesma nota continua sendo recusada como repetida.
- **CA-08** (RN-08) Dadas duas edições a partir da mesma versão, então a segunda recebe 409 com `EDICAO_CONCORRENTE`.
- **CA-09** (RN-10) Dado um banco com notas de `Aços Brasil Ltda` e `AÇOS BRASIL LTDA`, quando a V30 roda, então os dois entram ativos e nenhum texto de nota ou lote muda; num banco vazio, a tabela nasce vazia.
- **CA-10** Dado um usuário sem a permissão da ação, então recebe 403 na API e não vê o botão; dado quem só tem `NOTA_FISCAL_REGISTRAR`, então consegue listar os fornecedores, mas não alterá-los.
- **CA-11** (RN-09) Dadas as quatro ações, então cada uma gera um evento na trilha com o responsável.
- **CA-12** A tela de fornecedores trata carregando, vazio, erro e filtro sem resultado, e funciona em 360 px.
- **CA-13** Dada a tela de entrada de nota já preenchida, quando o fornecedor não existe e tenho `FORNECEDOR_CADASTRAR`, então o cadastro abre ali mesmo, volta com ele escolhido e nada do que digitei se perde; sem a permissão, o campo explica a quem pedir.

## Contrato e dados

- **Endpoints novos**, em `/api/v1/fornecedores`: `GET` (paginado, com `busca` por nome ou CNPJ e `ativo`), `GET /{id}`, `POST`, `PUT /{id}` (com `versao` obrigatória), `POST /{id}/desativar` e `POST /{id}/reativar`.
- **Nota e lote:** nenhum campo muda. `fornecedor` continua sendo o nome, na entrada e na saída.
- **Mudança de comportamento:** `POST` de nota fiscal passa a recusar com 422 um fornecedor não cadastrado, que hoje é aceito. (P3)
- **Trilha:** entidade nova `FORNECEDOR`; `tipoEntidade` já é extensível na resposta (ADR-0043).
- **Migração V30:** tabela `fornecedor` (`id`, `nome` único, `cnpj` único e opcional, `ativo`, `versao` e assinatura), carga dos nomes existentes, índices e chaves estrangeiras de `nota_fiscal_entrada.fornecedor` e `lote.fornecedor` para `fornecedor.nome`, com `ON UPDATE CASCADE`.
- **Por que a chave é o nome:** é a escolha do ADR-0043, pelos mesmos motivos. A duplicidade de nota e a de lote já são índices sobre o nome e continuam valendo depois de uma troca, sem mudar consulta nem resposta. Com o `id`, seria preciso uma coluna nova em duas tabelas, refazer os dois índices e mudar as buscas. O custo é regravar notas e lotes do fornecedor ao renomear: 0,8 s para 5 mil de cada, em teste local.
- **Carga de demonstração:** cadastra os fornecedores antes das notas, sem CNPJ, para não usar o número de uma empresa real.
- **Não muda:** etiqueta do lote, busca de notas e de lotes, rastreabilidade e estoque.

## Dados pessoais

| Item | Situação |
|---|---|
| Dados tratados | Nome e CNPJ do fornecedor. Dado de empresa, em regra, não é dado pessoal, segundo a [ANPD](https://www.gov.br/anpd/pt-br/acesso-a-informacao/perguntas-frequentes/perguntas-frequentes/2-dados-pessoais/2-3-quais-dados-sao). MEI e empresário individual são zona cinzenta: o nome da empresa pode ser o da pessoa. |
| Finalidade | Identificar a origem do material (rastreabilidade e recall) e impedir nota repetida |
| Minimização | Sem CPF, contato, telefone, e-mail, endereço, dado bancário nem campo de observação livre. A tela pede o nome da empresa, não o de uma pessoa. |
| Controles | Permissões no servidor, trilha de alterações e CNPJ fora dos logs da aplicação |
| Correção | Pela edição. O nome antigo permanece na trilha. |
| Pendente de revisão humana (Jurídico ou encarregado) | Base legal, prazo de guarda e o que fazer com o nome na trilha se um titular pedir eliminação |

Esta seção registra controles técnicos. Ela não afirma conformidade com a LGPD.

## Premissas

- Podem ser centenas de fornecedores: o campo da nota busca no servidor enquanto a pessoa digita, em vez de carregar todos.
- Grafias diferentes que já existem entram como fornecedores separados, porque a migração não altera notas. O gestor desativa o que sobrar.
- O CNPJ é opcional porque os registros atuais não o têm. O cadastro não consulta a Receita Federal.
- O CNPJ segue o [manual da Receita](https://www.gov.br/receitafederal/pt-br/centrais-de-conteudo/publicacoes/documentos-tecnicos/cnpj/manual-dv-cnpj.pdf): 12 posições com números ou letras de A a Z e dois dígitos numéricos. O mesmo caractere repetido nas 14 posições é recusado.
- Fica no monólito, como pede a issue: não há motivo medido para um microsserviço.

## Fora de escopo

- Contatos, endereço, condições de pagamento e dados bancários.
- Fornecedor pessoa física (CPF).
- Unir dois fornecedores em um.
- Avaliação, bloqueio por qualidade e materiais homologados por fornecedor.
- Importar o XML da nota fiscal.

## Perguntas em aberto

| # | Pergunta | Dono | Resposta (data) |
|---|---|---|---|
| P1 | Quais dados guardar? | Usuário | Nome e CNPJ opcional, sem contatos nem CPF (2026-12-24) |
| P2 | Mudar o nome do fornecedor muda também nas notas e nos lotes antigos? | Usuário | Sim, com o nome da época na trilha (2026-12-24) |
| P3 | A nota pode passar a recusar fornecedor não cadastrado? | Usuário | Sim, com 422 e atalho de cadastro na tela da nota (2026-12-24) |

## Riscos e rollback

- **Recebimento parado:** com um fornecedor novo e ninguém com permissão para cadastrar, a nota não entra. O atalho do CA-13 reduz o risco; os perfis de quem recebe material precisam ser revistos no deploy.
- **Desativar ou renomear durante o lançamento:** o lançamento trava a linha do fornecedor até gravar, então as operações entram em fila (CA-06). Uma tela aberta com o nome antigo recebe 422, com a orientação de escolher de novo.
- **Entre T1 e T4:** com a T1 no ar, a API já recusa nome desconhecido e a tela ainda aceita texto livre. As quatro tarefas vão na mesma release para a produção.
- **Rollback:** a versão anterior funciona com a tabela nova, mas as chaves estrangeiras recusariam um fornecedor não cadastrado. Antes de voltar o código: remover as duas chaves e desmarcar as quatro permissões dos perfis. Os eventos de fornecedor usam um tipo que o código antigo não conhece; o caminho seguro é manter os valores novos nos enums.
- **Backup** antes de aplicar em ambiente com dados reais.

## Tarefas

| # | Tarefa (um PR) | Critérios | Status | PR |
|---|---|---|---|---|
| T1 | V30, ADR-0050, carga de demonstração e validação do fornecedor ao lançar a nota | CA-04 (API), CA-06 (desativação), CA-09 | Concluída | [358](https://github.com/Krsoliveira/pcp-inteligente-producao/pull/358) |
| T2 | Cadastro no backend, em três PRs: cadastrar e consultar, com o CNPJ; editar, desativar e reativar; endpoints e permissões | CA-01, CA-02, CA-05 a CA-08, CA-10 (API), CA-11 | Concluída | [359](https://github.com/Krsoliveira/pcp-inteligente-producao/pull/359), [360](https://github.com/Krsoliveira/pcp-inteligente-producao/pull/360), [361](https://github.com/Krsoliveira/pcp-inteligente-producao/pull/361) |
| T3 | Tela de fornecedores, em dois PRs: consulta, situação e histórico; cadastro e edição | CA-10 (tela), CA-12 | Concluída | [362](https://github.com/Krsoliveira/pcp-inteligente-producao/pull/362), [363](https://github.com/Krsoliveira/pcp-inteligente-producao/pull/363) |
| T4 | Escolher o fornecedor na entrada de nota, com o atalho de cadastro | CA-03, CA-04 (tela), CA-13 | Em revisão | |

## Rastreabilidade

| Critério | Teste |
|---|---|
| CA-03, CA-04 (tela), CA-13 | `EntradaNotaFiscalDialog.test.tsx` |
| CA-04 (API) | `RegistrarEntradaNotaFiscalTest`, `FornecedorDaNotaApiTest` |
| CA-01, CA-08, CA-11 | `CadastroDeFornecedoresTest` (regras), `FornecedoresApiTest` |
| CA-02 | `CnpjTest`, `CadastroDeFornecedoresTest` (regras), `FornecedoresApiTest` |
| CA-05 | `FornecedoresApiTest` |
| CA-06 | `FornecedorDaNotaApiTest`, `FornecedoresApiTest` |
| CA-07 | `CadastroDeFornecedoresTest` (regras), `FornecedoresNoBancoTest`, `FornecedoresApiTest` |
| CA-09 | `FornecedorMigracaoTest` |
| CA-10 | `FornecedoresApiTest`, `FornecedoresPage.test.tsx`, `navegacao.test.tsx` |
| CA-12 | `FornecedoresPage.test.tsx`; 360 px conferido no navegador |
