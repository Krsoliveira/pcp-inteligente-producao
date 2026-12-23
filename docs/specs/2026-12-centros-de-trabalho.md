# Spec: Cadastro de centros de trabalho

- **Status**: Implementada (aprovada em 2026-12-23)
- **Data**: 2026-12-23
- **Issue**: [#226](https://github.com/Krsoliveira/pcp-inteligente-producao/issues/226)
- **ADRs relacionados**: [0020](../adr/0020-controle-de-acesso-por-perfil.md) (permissões), [0022](../adr/0022-dashboard-acionavel.md) (atrasos por centro), [0034](../adr/0034-bloqueio-otimista-na-edicao.md) (edição concorrente), [0043](../adr/0043-centro-de-trabalho-ligado-pelo-nome.md) (esta decisão)
- **Risco**: Alto (migração de banco, permissões e regra nova em endpoints públicos)

## Problema

O centro de trabalho é um texto na ordem. A API aceita qualquer valor, e as telas de criar e de editar ordem oferecem uma lista de oito nomes fixa no código. Abrir, renomear ou desativar um centro exige mudar o código, e um nome escrito de outro jeito pela API divide o centro em dois no gráfico de atrasos.

## Quem usa e o que pode fazer

| Permissão | Pode |
|---|---|
| `CENTRO_VISUALIZAR` (nova) | Abrir a tela de centros e consultar |
| `CENTRO_CADASTRAR` (nova) | Cadastrar um centro |
| `CENTRO_EDITAR` (nova) | Mudar nome e descrição |
| `CENTRO_DESATIVAR` (nova) | Desativar e reativar |
| `ORDEM_CRIAR` ou `ORDEM_EDITAR` | Consultar os centros para escolher um na ordem, mesmo sem `CENTRO_VISUALIZAR` |

As quatro permissões nascem só no Administrador, como manda o ADR-0020. A última linha evita que quem já cria ordens pare de conseguir criá-las.

## Regras de negócio

- **RN-01** O centro tem nome obrigatório (até 60 caracteres), descrição opcional (até 200) e situação: ativo ou inativo. Nasce ativo.
- **RN-02** O nome não se repete entre centros, ativos ou não, sem diferenciar maiúsculas de minúsculas.
- **RN-03** Ordem nova só aceita centro cadastrado e ativo. (P2)
- **RN-04** Ao editar uma ordem, ela pode manter o centro que já tem, mesmo inativo. Um centro diferente precisa estar ativo.
- **RN-05** Desativar não mexe nas ordens: elas continuam mostrando o centro e seguem o fluxo normal até a conclusão.
- **RN-06** Não há exclusão. Um centro inativo pode ser reativado.
- **RN-07** Renomear vale para todas as ordens do centro, inclusive as antigas. A trilha guarda o nome de cada época. (P1)
- **RN-08** Duas edições simultâneas não se sobrepõem: a segunda recebe 409 (ADR-0034).
- **RN-09** A trilha registra cadastro, alteração (de → para), desativação e reativação.
- **RN-10** A migração cadastra como ativos os oito centros oferecidos hoje e os demais nomes que já existem nas ordens. `Não informado`, valor que a V3 deu às ordens antigas, entra como inativo. Nenhuma ordem muda. (P3)

## Critérios de aceite

- **CA-01** (RN-01, RN-02) Dado o centro `Montagem`, quando cadastro `montagem`, então recebo 409; com nome vazio ou acima de 60 caracteres, 400.
- **CA-02** (RN-03) Dado um centro desativado, quando crio uma ordem, então ele não aparece para escolha e, pela API, recebo 422.
- **CA-03** (RN-03) Dado um nome não cadastrado, quando crio ou edito uma ordem, então recebo 422 e nada é gravado.
- **CA-04** (RN-04) Dada uma ordem em planejamento com centro desativado, quando mudo só a quantidade, então a edição é aceita; quando troco para outro centro inativo, recebo 422.
- **CA-05** (RN-05) Dado um centro com ordens, quando o desativo, então as ordens continuam mostrando o centro e podem ser liberadas e concluídas.
- **CA-06** (RN-03) Dadas a desativação do centro e a criação de uma ordem nele ao mesmo tempo, então ou a ordem é criada antes da desativação, ou é recusada com 422; nunca há erro 500.
- **CA-07** (RN-07) Dado um centro com ordens, quando o renomeio, então ordens, filtro e gráfico de atrasos mostram o nome novo, e a trilha mostra o antigo e o novo.
- **CA-08** (RN-08) Dadas duas edições a partir da mesma versão, então a segunda recebe 409 com `EDICAO_CONCORRENTE`.
- **CA-09** (RN-10) Dado um banco com ordens em `Usinagem CNC`, `Corte` e `Não informado`, quando a V26 roda, então os textos das ordens não mudam, os dois primeiros ficam ativos e o último, inativo.
- **CA-10** (RN-10) Dado um banco vazio, quando a V26 roda, então existem os oito centros ativos.
- **CA-11** Dado um usuário sem a permissão da ação, então recebe 403 na API e não vê o botão; dado quem só tem `ORDEM_CRIAR`, então consegue listar os centros, mas não alterá-los.
- **CA-12** (RN-09) Dadas as quatro ações, então cada uma gera um evento na trilha com o responsável.
- **CA-13** A tela de centros trata carregando, vazio, erro e filtro sem resultado, e funciona em 360 px.
- **CA-14** As telas de criar e de editar ordem usam os centros do cadastro; a lista fixa sai do código. Sem nenhum centro ativo, o campo explica o motivo.

## Contrato e dados

- **Endpoints novos**, em `/api/v1/centros-de-trabalho`: `GET` (paginado, com `busca` e `ativo`), `GET /{id}`, `POST`, `PUT /{id}` (com `versao` obrigatória), `POST /{id}/desativar` e `POST /{id}/reativar`.
- **Ordem:** nenhum campo muda. `centroDeTrabalho` continua sendo o nome, na entrada e na saída.
- **Trilha:** a entidade nova `CENTRO_DE_TRABALHO` torna `tipoEntidade` uma lista extensível na resposta da auditoria (ADR-0043).
- **Mudança de comportamento:** `POST` e `PUT` de ordens passam a recusar com 422 um centro não cadastrado, que hoje é aceito. (P2)
- **Migração V26:** tabela `centro_de_trabalho` (`id`, `nome` único, `descricao`, `ativo`, `versao` e assinatura), carga inicial e chave estrangeira de `ordem_producao.centro_de_trabalho` para `centro_de_trabalho.nome`, com `ON UPDATE CASCADE`.
- **Por que a chave é o nome, e não o `id`:** a ordem, o filtro por centro, o gráfico de atrasos e a resposta da API já usam o nome. Assim nada disso muda, e o próprio banco propaga a troca de nome. O custo é regravar as ordens do centro ao renomear, o que é raro. Com o `id`, seriam necessárias uma coluna nova, a conversão de todas as ordens e a mudança das consultas. A comparação completa está no ADR-0043.
- **Não muda:** dashboard, relatórios e filtro por centro.

## Premissas

- São dezenas de centros, não centenas. O campo da ordem carrega até 100 ativos, o teto de paginação do projeto, e avisa se houver mais.
- Nomes que já existem com grafias diferentes, como `Montagem` e `montagem`, entram como centros separados, porque a migração não altera ordens. O gestor desativa o que sobrar. As telas nunca permitiram isso; só a API.

## Fora de escopo

- Capacidade, turno, custo por hora e calendário do centro.
- Roteiro com mais de um centro por ordem.
- Unir dois centros em um.
- Filtro por centro na tela de pesquisa de ordens.

## Perguntas em aberto

| # | Pergunta | Dono | Resposta (data) |
|---|---|---|---|
| P1 | Renomear um centro muda o nome nas ordens antigas? | Usuário | Sim: é o mesmo posto, e o nome da época fica na trilha (2026-12-23) |
| P2 | A API pode passar a recusar centro não cadastrado? | Usuário | Sim, com 422. O único cliente conhecido é o nosso frontend, que só envia os oito nomes (2026-12-23) |
| P3 | Quais centros já nascem cadastrados? | Usuário | Os oito da lista atual mais os que existem nas ordens (2026-12-23) |

## Riscos e rollback

- **Desativar ou renomear durante a criação de uma ordem:** a criação trava a linha do centro até gravar, então as duas operações entram em fila (CA-06).
- **Tela de edição aberta durante a troca de nome:** ela envia o nome antigo e recebe 422, com a orientação de recarregar. Nada é gravado errado.
- **Rollback:** a versão anterior funciona com a tabela nova, mas a chave estrangeira recusaria um centro não cadastrado. Antes de voltar o código: remover essa chave e desmarcar as quatro permissões dos perfis, porque o código antigo não as reconhece. Os eventos da trilha de centros também usam um tipo que ele não conhece; o caminho seguro é manter os valores novos nos enums.
- **Backup** antes de aplicar em ambiente com dados reais.

## Tarefas

| # | Tarefa (um PR) | Critérios | Status | PR |
|---|---|---|---|---|
| T1 | V26, ADR-0043 e validação do centro ao criar e editar a ordem | CA-02 (API), CA-03, CA-04, CA-06 (desativação), CA-09, CA-10 | Concluída | [#303](https://github.com/Krsoliveira/pcp-inteligente-producao/pull/303) |
| T2 | Cadastro no backend, em dois PRs: casos de uso, persistência e trilha; depois, endpoints e permissões | CA-01, CA-05 a CA-08, CA-11 (API), CA-12 | Concluída | [#304](https://github.com/Krsoliveira/pcp-inteligente-producao/pull/304), [#305](https://github.com/Krsoliveira/pcp-inteligente-producao/pull/305) |
| T3 | Tela de centros de trabalho | CA-11 (tela), CA-13 | Concluída | [#306](https://github.com/Krsoliveira/pcp-inteligente-producao/pull/306) |
| T4 | Criar e editar ordem com os centros do cadastro | CA-02 (tela), CA-14 | Concluída | [#307](https://github.com/Krsoliveira/pcp-inteligente-producao/pull/307) |

Os testes de integração que usam nomes fora da lista, como `Usinagem`, são ajustados na T1.

## Rastreabilidade

Completada em cada PR.

| Critério | Teste |
|---|---|
| CA-01 | `CadastroDeCentrosTest.nomeInvalido`, `CentrosDeTrabalhoApiTest.validacao`, `CentrosDeTrabalhoApiTest.cadastroSimultaneo` |
| CA-02 | `CriarOrdemProducaoTest.centroInvalido`, `EdicaoDaOrdemApiTest.centroDaOrdem`, `CriarOrdemDialog.test.tsx` (centro de trabalho) |
| CA-03 | `CriarOrdemProducaoTest.centroInvalido`, `EdicaoDaOrdemApiTest.centroDaOrdem` |
| CA-04 | `EditarOrdemProducaoTest.centroDesativado`, `EdicaoDaOrdemApiTest.centroDaOrdem` |
| CA-05 | `CentrosDeTrabalhoApiTest.desativar` |
| CA-06 | `EdicaoDaOrdemApiTest.criacaoEsperaADesativacao`, `CentrosDeTrabalhoApiTest.ordemDuranteAMudanca` |
| CA-07 | `CadastroDeCentrosTest.edita`, `CentrosDeTrabalhoApiTest.renomear` |
| CA-08 | `CadastroDeCentrosTest.versaoAntiga`, `CentrosDeTrabalhoApiTest.edicaoSimultanea` |
| CA-09 | `CentroDeTrabalhoMigracaoTest.preservaOQueExiste` |
| CA-10 | `CentroDeTrabalhoMigracaoTest.bancoVazio` |
| CA-11 (API) | `CentrosDeTrabalhoApiTest.permissoes` |
| CA-11 (tela) | `CentrosDeTrabalhoPage.test.tsx` (permissões), `navegacao.test.tsx` |
| CA-12 | `CadastroDeCentrosTest.edita`, `CadastroDeCentrosTest.situacao`, `CentrosDeTrabalhoApiTest.renomear` |
| CA-13 | `CentrosDeTrabalhoPage.test.tsx` (consulta); 360 px conferido no navegador |
| CA-14 | `CriarOrdemDialog.test.tsx` (centro de trabalho), `EditarOrdemDialog.test.tsx` |
