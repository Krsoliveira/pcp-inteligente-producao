# Spec: Exportar em PDF com layouts de colunas

- **Status**: Implementada; aprovada em 2026-12-24
- **Data**: 2026-12-24
- **Issue**: [#338](https://github.com/Krsoliveira/pcp-inteligente-producao/issues/338)
- **ADRs relacionados**: [0020](../adr/0020-controle-de-acesso-por-perfil.md) (permissões), [0023](../adr/0023-relatorios-consumo-de-ordens.md) (relatório de consumo), [0034](../adr/0034-bloqueio-otimista-na-edicao.md) (edição concorrente)
- **Risco**: T1, normal (só frontend, com dependência nova). T2, alto (migração de banco e API nova).

## Problema

O consumo de ordens e o estoque saem em CSV, bom para calcular em planilha. Falta uma saída pronta para imprimir, enviar ou arquivar. Além disso, cada pessoa precisa de colunas diferentes e não deveria escolhê-las de novo a cada vez.

## Quem usa e o que pode fazer

| Permissão | Pode |
|---|---|
| `RELATORIO_CONSUMO_VISUALIZAR` | Exportar o consumo de ordens em PDF e guardar layouts dele |
| `ESTOQUE_VISUALIZAR` | Exportar o estoque em PDF e guardar layouts dele |

Não há permissão nova. O layout é pessoal: ninguém vê nem altera o de outra pessoa, nem o Administrador.

## Regras de negócio

**PDF**

- **RN-01** O PDF traz todas as linhas do resultado, com os filtros e a ordenação da tela, e não só a página visível. O limite é o mesmo do CSV: 5.000 linhas.
- **RN-02** A pessoa escolhe quais colunas aparecem, em que ordem, e a orientação da página (retrato ou paisagem). É preciso ao menos uma coluna.
- **RN-03** As colunas disponíveis são as mesmas do CSV de cada relatório. Na primeira vez, todas vêm marcadas, em paisagem.
- **RN-04** O PDF, em A4, mostra o título, os filtros aplicados (inclusive os das colunas) e a data e hora de emissão. Cada página repete o cabeçalho da tabela e traz "Página X de Y".
- **RN-05** Nenhum texto sai trocado ou some sem aviso. Um caractere que a fonte não tem aparece como `?`. Texto longo quebra em mais linhas, sem ser cortado.
- **RN-06** Se a geração falhar, a tela avisa e nenhum arquivo é baixado.

**Layout**

- **RN-07** Um layout guarda nome (obrigatório, até 60 caracteres), relatório, colunas na ordem escolhida e orientação. Não guarda filtros nem período.
- **RN-08** O nome não se repete entre os layouts da mesma pessoa no mesmo relatório, sem diferenciar maiúsculas de minúsculas.
- **RN-09** Cada pessoa pode ter até 20 layouts por relatório.
- **RN-10** Só quem criou consulta, altera e exclui o layout. Para os demais, ele não existe (404).
- **RN-11** Excluir é definitivo e pede confirmação. Nenhum outro dado depende do layout.
- **RN-12** Se uma coluna do layout deixar de existir em uma versão futura, ela é ignorada e as outras continuam valendo. Se não sobrar nenhuma, valem todas as colunas.
- **RN-13** Duas edições simultâneas não se sobrepõem: a segunda recebe 409 (ADR-0034).

## Critérios de aceite

- **CA-01** (RN-01) Dado um resultado com mais de uma página, filtrado e ordenado, quando exporto, então o PDF traz as mesmas linhas do CSV, na mesma ordem.
- **CA-02** (RN-02) Dadas três colunas marcadas e reordenadas, quando exporto, então o PDF traz só elas, nessa ordem; sem nenhuma marcada, não consigo gerar.
- **CA-03** (RN-03) Dado o primeiro uso, quando abro a janela, então todas as colunas estão marcadas, na ordem do CSV, em paisagem.
- **CA-04** (RN-04) Dado um PDF de várias páginas, então todas têm cabeçalho e "Página X de Y", e a primeira traz título, filtros e emissão.
- **CA-05** (RN-05) Dada a descrição `Ø40 × 3 ≥ 10 µm`, então ela sai igual no PDF; dado um caractere sem suporte, sai `?`; dada uma descrição longa, ela aparece inteira.
- **CA-06** (RN-06) Dada uma falha ao buscar uma página do estoque, então vejo o aviso e nada é baixado.
- **CA-07** (RN-07) Dado um layout salvo, quando entro em outro computador e o escolho, então as colunas, a ordem e a orientação voltam como salvei.
- **CA-08** (RN-07, RN-08) Dado o layout `Semanal`, quando salvo outro `semanal` no mesmo relatório, então recebo 409; no outro relatório, é aceito; com nome vazio, acima de 60 caracteres ou sem colunas, 400.
- **CA-09** (RN-09) Dados 20 layouts em um relatório, quando salvo mais um, então recebo 422 com a orientação de excluir algum, mesmo com dois envios ao mesmo tempo.
- **CA-10** (RN-10) Dado o layout de outra pessoa, quando tento alterá-lo ou excluí-lo pela API, então recebo 404 e nada muda; a minha lista não o mostra.
- **CA-11** Dado quem não tem a permissão do relatório, quando consulta ou salva um layout dele, então recebe 403.
- **CA-12** (RN-12) Dado um layout com uma coluna que não existe mais, quando o escolho, então as demais são aplicadas.
- **CA-13** (RN-13) Dadas duas edições a partir da mesma versão, então a segunda recebe 409 com `EDICAO_CONCORRENTE`.
- **CA-14** A janela funciona só com o teclado, inclusive para reordenar, e em 360 px. Trata carregando, sem layouts e erro; se os layouts não carregarem, ainda dá para exportar.
- **CA-15** (RN-11) Dado um layout, quando peço para excluí-lo, então a tela pede confirmação com o nome dele; depois de confirmar, ele sai da lista e o nome pode ser usado de novo.

## Tela

O botão "Exportar CSV" ganha ao lado "Exportar PDF", que abre uma janela com:

1. a lista de layouts salvos (T3);
2. as colunas, com caixa de seleção e botões de subir e descer, em vez de só arrastar, para funcionar com teclado e no celular;
3. a orientação da página;
4. os botões "Gerar PDF" e, na T3, "Salvar layout", "Renomear" e "Excluir".

## Contrato e dados

- **PDF:** não muda a API. É gerado no navegador, com os dados que o CSV já usa.
- **Endpoints novos** (T2), em `/api/v1/layouts-de-relatorio`: `GET ?relatorio=`, `POST`, `PUT /{id}` (com `versao` obrigatória) e `DELETE /{id}`. A lista não é paginada porque tem no máximo 20 itens.
- **Campos:** `id`, `relatorio` (`CONSUMO_DE_ORDENS` ou `ESTOQUE`), `nome`, `colunas` (lista ordenada de chaves), `orientacao` (`RETRATO` ou `PAISAGEM`) e `versao`. O dono vem sempre do login, nunca da requisição.
- **Validação das colunas:** o servidor confere quantidade (1 a 30), formato e repetição. Quais chaves existem é assunto da tela, que as define; por isso vale a RN-12.
- **Migração** (T2, V29): tabela `layout_de_relatorio`, ligada a `usuario` com exclusão em cascata e com nome único por usuário e relatório. Nenhuma tabela existente muda.
- **Não muda:** o CSV, os endpoints atuais, os perfis e as permissões.

## Biblioteca de PDF

Comparação feita em 2026-12-24, em Node, nesta máquina, com 11 colunas. O `npm audit` não apontou vulnerabilidade em nenhuma, e todas têm licença MIT.

| Biblioteca | Tamanho comprimido | 500 linhas | 5.000 linhas |
|---|---|---|---|
| **jsPDF 4.2.1 + AutoTable 5.0.9** | 143 KB | 0,5 s | 3,0 s |
| pdfmake 0.3.16 | 777 KB, com as fontes | 0,5 s | 3,6 s |
| @react-pdf/renderer 4.9.2 | 467 KB, sem o React | 2,4 s | mais de 35 s |

**Escolha: jsPDF com AutoTable**, com dois cuidados:

- **Fonte incorporada.** Com a fonte padrão, o jsPDF troca caracteres sem avisar: no teste, `≥ 10 ≤ 20` saiu como `"e 10 "d 20`. Com a Roboto incorporada, saiu certo, com cerca de 190 KB a mais e 3,7 s para 5.000 linhas (186 páginas). O que a fonte não tem some do texto, daí a troca por `?` da RN-05.
- **Carga sob demanda.** Biblioteca e fonte só são baixadas ao gerar o primeiro PDF, para não pesar nas telas. Os módulos opcionais do jsPDF (HTML e SVG) não são usados.

A geração ocupa a página por alguns segundos no limite de linhas. A tela mostra "Gerando PDF…" antes de começar.

## Premissas

- Os layouts não geram eventos na trilha de auditoria: são preferência pessoal, sem efeito na produção.
- A exportação em PDF, como a do CSV, não fica na trilha.
- Não há layout padrão automático: a janela abre com todas as colunas, e a pessoa escolhe o layout.
- O PDF depende do [PR 337](https://github.com/Krsoliveira/pcp-inteligente-producao/pull/337), que reúne todas as páginas do estoque.

## Fora de escopo

- Editor visual livre: posição dos elementos, logotipo, fontes e cores.
- Compartilhar layouts entre pessoas.
- Totais, agrupamentos e gráficos no PDF.
- Excel, envio por e-mail e geração agendada.
- As demais listagens. A janela e a API ficam prontas para recebê-las, sem código antecipado para isso.

## Perguntas em aberto

| # | Pergunta | Dono | Resposta (data) |
|---|---|---|---|
| P1 | Onde guardar os layouts? | Usuário | No banco, ligados ao usuário (2026-12-24) |
| P2 | Quem vê um layout? | Usuário | Só quem o criou, nesta versão (2026-12-24) |
| P3 | Onde gerar o PDF? | Usuário | No navegador (2026-12-24) |
| P4 | O layout também define as colunas do CSV? | Usuário | Não. O CSV continua completo, porque na planilha é fácil apagar colunas (2026-12-24) |
| P5 | O PDF mostra o nome de quem o emitiu? | Usuário | Não, só a data e hora. O arquivo circula fora do sistema, e o nome é dado pessoal (2026-12-24) |

## Riscos e rollback

- **Dado errado no papel:** é o maior risco, porque ninguém confere o PDF com a tela. Os testes leem o texto do PDF gerado e o comparam com as linhas (CA-01, CA-05).
- **Acesso ao layout de outra pessoa:** a consulta filtra sempre pelo dono, com teste de abuso (CA-10).
- **Dependência nova:** passa pela auditoria de dependências do CI e pela SBOM.
- **Rollback da T1 e da T3:** reverter o PR.
- **Rollback da T2:** reverter o código. A versão anterior ignora a tabela, que pode ficar. Apagá-la perde os layouts salvos.
- **Backup** antes de aplicar a migração em ambiente com dados reais.

## Tarefas

| # | Tarefa (um PR) | Critérios | Status | PR |
|---|---|---|---|---|
| T1 | PDF com escolha de colunas e ADR da biblioteca, no consumo e no estoque. Sem salvar layout | CA-01 a CA-06, CA-14 (sem layouts) | Concluída | [#341](https://github.com/Krsoliveira/pcp-inteligente-producao/pull/341), [#343](https://github.com/Krsoliveira/pcp-inteligente-producao/pull/343) |
| T2 | Migração, domínio, casos de uso e API dos layouts. Novo aval do usuário antes do código | CA-08 a CA-11, CA-13 e CA-15 (API) | Implementada | [#346](https://github.com/Krsoliveira/pcp-inteligente-producao/pull/346) (regras), [#347](https://github.com/Krsoliveira/pcp-inteligente-producao/pull/347) (API) |
| T3 | Salvar, escolher, renomear e excluir layouts na tela | CA-07, CA-12 e CA-14; CA-09, CA-13 e CA-15 (tela) | Implementada | [#348](https://github.com/Krsoliveira/pcp-inteligente-producao/pull/348) |

Se a T1 passar de 400 linhas, o consumo e o estoque vão em PRs separados. A T2 passa do limite do CI e vai em dois: tabela e regras; depois, persistência e API.

## Rastreabilidade

Completada em cada PR.

| Critério | Teste |
|---|---|
| CA-01 | `pdf.test.ts` (várias páginas), `RelatorioConsumoOrdensPage.test.tsx` e `EstoqueResultadosPage.test.tsx` (exportar PDF) |
| CA-02 | `ExportarPdf.test.tsx`, `pdf.test.ts` (orientação) |
| CA-03 | `ExportarPdf.test.tsx` |
| CA-04 | `pdf.test.ts`; filtros descritos em `RelatorioConsumoOrdensPage.test.tsx` e `EstoqueResultadosPage.test.tsx` |
| CA-05 | `pdf.test.ts` |
| CA-06 | `ExportarPdf.test.tsx`, `EstoqueResultadosPage.test.tsx` |
| CA-07 | `LayoutsSalvos.test.tsx` |
| CA-08 | `LayoutDeRelatorioTest`, `LayoutsDeRelatorioTest`, `LayoutsDeRelatorioApiTest` |
| CA-09 | `LayoutsDeRelatorioTest`; dois envios simultâneos em `LayoutsDeRelatorioApiTest` |
| CA-10, CA-11 | `LayoutsDeRelatorioTest`, `LayoutsDeRelatorioApiTest` |
| CA-12 | `layoutDeColunas.test.ts` |
| CA-13 | `LayoutsDeRelatorioTest`; duas edições simultâneas em `LayoutsDeRelatorioApiTest` |
| CA-15 (API) | `LayoutsDeRelatorioApiTest` |
| CA-09, CA-13, CA-14 e CA-15 (tela) | `LayoutsSalvos.test.tsx` |
| CA-14 (sem layouts) | `ExportarPdf.test.tsx` (teclado); 360 px conferido no navegador |
