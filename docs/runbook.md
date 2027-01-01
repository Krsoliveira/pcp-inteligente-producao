# Runbook — operação do PCP

Como operar o sistema no dia a dia. A montagem do Railway (serviços, variáveis, domínio) está em [`deploy.md`](deploy.md); aqui fica o que se faz depois.

## Ambientes (estado em 07/12/2026)

| Ambiente | Situação | Publica a partir de | Endereço |
|---|---|---|---|
| **staging** | No ar | `develop` (a cada merge) | https://frontend-staging-7ed9c118.up.railway.app |
| **production** | **Desligado** (decisão do dono, custo) | `main` | `pcp.krsoliveira.com.br` (responde 404) |

- Cada ambiente tem banco, segredos (`JWT_SECRET`) e administrador próprios. Nunca copie segredo de um para o outro.
- Com a produção desligada **não se faz release para a `main`**: um merge nela religa o deploy da produção.

## Deploy do staging

Automático: merge na `develop` → o Railway espera o CI da `develop` e publica `backend` e `frontend`.

Conferir depois de cada deploy:
1. Railway → staging → os três serviços em *Online*.
2. Logs do `backend`: `Started PcpApplication` e nenhuma linha `ERROR` do aplicativo (a linha `Picked up JAVA_TOOL_OPTIONS` sai marcada como erro, mas é aviso normal da JVM).
3. Login no endereço do staging.

## Release para a produção (quando ela for religada)

1. Religar a produção (abaixo) e conferir que ela responde.
2. Branch `release/AAAA-MM-DD` a partir da `develop`; PR para a `main` com o título `release: AAAA-MM-DD (resumo)` e a label `ignore-for-release`, para ele não aparecer nas notas; merge commit depois do CI verde (o "apagar branch ao mergear" está ligado: por isso a branch de release, e não a `develop`).
3. Trazer a `main` de volta para a `develop` (`git merge --ff-only origin/main` e push, se a `develop` não andou).
4. Se a release tem migração: backup manual do Postgres da produção **antes** do merge.
5. Tag de versão semântica no commit de merge da `main` (a primeira é `v1.0.0`): `git tag -a vX.Y.Z -m "vX.Y.Z" origin/main && git push origin vX.Y.Z`. O workflow `Release` confere que a tag está na `main`, monta as imagens, barra HIGH/CRITICAL com correção e cria a GitHub Release com as notas dos PRs, agrupadas pela label de tipo (`.github/release.yml`), e três SBOMs (CycloneDX) anexadas: imagem do backend, imagem do frontend e dependências do frontend.
   - Ensaio sem publicar: *Actions* → `Release` → *Run workflow*; as SBOMs ficam como artefato da execução.
   - A cada segunda-feira o CI varre de novo as SBOMs da última release (job `Varredura da SBOM`), para pegar CVE publicada depois dela. Enquanto não há release, varre as do último CI verde da `develop`, guardadas por 90 dias; sem nenhuma das duas, o job falha.

## Religar a produção

1. Railway → ambiente `production` → `Postgres` → *Deploy* (o volume com os dados continua lá).
2. `backend` e `frontend` → *Redeploy* do último deploy (ou merge de uma release na `main`).
3. Conferir: `Schema "public" is up to date` (ou as migrações novas) nos logs do backend, login em `pcp.krsoliveira.com.br`.

## Desligar a produção

1. Backup manual do Postgres (sem validade; os automáticos continuam com ela desligada).
2. `railway down -s frontend -e production -y`, depois `backend` e `Postgres`. Serviços, variáveis e volume ficam guardados.

## Rollback

| Situação | Como desfazer |
|---|---|
| Deploy ruim (código) | Railway → serviço → deploy anterior → *Redeploy*; depois `git revert` do merge na branch e PR |
| Migração ruim | Migração **nova** que corrige (nunca editar a aplicada); se houve perda de dado, [restaurar backup](#backup-e-restauração) |
| Configuração/variável ruim | Railway → *Variables* → voltar o valor; o serviço republica |

## Backup e restauração

- Automáticos no Postgres de cada ambiente: diários, semanais e mensais (aba *Backups*).
- Manuais sem validade da produção: `Manual` (07/11/2026) e `Antes de desligar a producao (2026-12-07)`.
- Apagar backup exige o código de dois fatores no painel.
- O botão *Restore* da linha do backup restaura **por cima**: troca o volume do banco por outro com os dados do backup. O caminho seguro é o *Restore into new service*, no menu **⋮** da mesma linha: cria um banco novo e não toca no original.

### Conferir um backup sem tocar no banco original

Ensaiado em 23/12/2026 com o backup de 07/12/2026 da produção (868 MB), que estava desligada e assim continuou.

1. **Restaurar em serviço novo:** Railway → ambiente do backup → `Postgres` → *Backups* → passar o mouse na linha → **⋮** → *Restore into new service*. Em *Details*, conferir que só aparecem o serviço `Postgres-restored-…` e o volume dele; então *Deploy*. A hora no nome está em UTC.
2. **Contar as linhas** no *Console* do serviço restaurado (só lê, e mostra só nomes de tabelas e totais):

   ```bash
   psql -P pager=off -U "$PGUSER" -d "$PGDATABASE" -c "SELECT table_name, (xpath('/row/c/text()', query_to_xml(format('select count(*) as c from public.%I', table_name), false, true, '')))[1]::text AS linhas FROM information_schema.tables WHERE table_schema='public' AND table_type='BASE TABLE' ORDER BY 1"
   ```

   As estatísticas de linhas do Railway não servem: depois da restauração elas vêm zeradas.
3. **Subir uma API temporária** no mesmo ambiente, sem domínio público, com a configuração do `backend` ([deploy](deploy.md)) e estas diferenças:
   - as variáveis `DB_*` apontam para o serviço restaurado (`${{Postgres-restored-….PGHOST}}` etc.);
   - `JWT_SECRET` novo, e nenhuma variável `ADMIN_*`;
   - código fixado em um commit: primeiro o da `main`, que prova o backup; depois o da `develop`, que ensaia a próxima release.
4. **Conferir nos logs:** `Successfully validated N migrations`, `Started PcpApplication` e `healthcheck succeeded`. Se a estrutura do banco não for a que o código espera, a aplicação não sobe (`ddl-auto=validate`).
5. **Contar de novo** e comparar: só podem mudar as tabelas que as migrações novas alteram.
6. **Apagar** a API temporária, o serviço restaurado e o **volume dele**, que não sai junto com o serviço. Conferir o nome e o identificador antes: o volume original é o `postgres-volume`.
7. **Conferir o ambiente:** os serviços originais no estado em que estavam e nenhuma mudança pendente.

| Etapa do ensaio | Resultado | Tempo |
|---|---|---|
| Banco restaurado | Abriu sem erro | 7 s de deploy, sem contar a cópia do backup |
| API com a `main` (`3ac9f6d`) | 22 migrações validadas, health check aprovado | 1 min 33 s |
| API com a `develop` (`c76dea5`) | Migrações 23 a 26 aplicadas, health check aprovado | 1 min 24 s |
| Linhas antes e depois | Iguais, fora as 4 migrações novas e os 8 centros de trabalho que a V26 cria | — |

**O que o ensaio não provou:** a produção não tinha material, lista técnica, lote, nota nem ordem. A conversão desses dados pelas migrações só foi exercitada nos testes. Também não foi ensaiada a restauração por cima do banco original.

## Quando o CI agendado falha

O CI roda toda segunda-feira, mesmo sem código novo, para pegar vulnerabilidade publicada depois do último merge.

| Check | Causa comum | O que fazer |
|---|---|---|
| Container scan | CVE nova no pacote da imagem base | O build já aplica `apk upgrade`; rodar o CI de novo pega a correção. Se não houver correção, esperar ou trocar a base |
| Dependency scan (Trivy) | CVE nova numa dependência | PR do Dependabot (atualização de segurança automática está ligada) |
| OWASP Dependency-Check | CVE alta ou crítica, inclusive em JavaScript dentro de um jar; exceção vencida; ou o espelho da base fora do ar ou velho | O resumo da execução lista as CVEs. Atualizar a dependência. Sem versão corrigida: issue `tipo:seguranca` e exceção com motivo e validade em `.github/owasp/excecoes.xml`. Se foi o espelho, rodar de novo mais tarde |
| Backend | Teste instável ou mudança externa | Ver o log; reproduzir local com `mvn -B verify` |
| DAST passivo | Cabeçalho de segurança perdido ou resposta que expõe detalhe interno | O log diz o alerta e a rota; o relatório completo está no artefato `relatorio-dast`. Corrigir, ou registrar a exceção com motivo |

O OWASP Dependency-Check não roda em PR. **Antes de cada release**, rode o CI à mão (Actions → *CI* → *Run workflow*, na
`develop`) e só siga com ele verde.

## DAST ativo

O workflow [DAST ativo](https://github.com/Krsoliveira/pcp-inteligente-producao/actions/workflows/dast-ativo.yml) ataca a
API toda quarta-feira, em ambiente descartável dentro do CI (ADR-0040).

- **Antes de cada release:** Actions → *DAST ativo* → *Run workflow*, na `develop`. Só siga com ele verde.
- **Falhou com alerta alto:** o detalhe está em *Security → Code scanning*, ferramenta ZAP. Não o copie para issue, PR ou
  commit público antes da correção; se precisar discutir, use um aviso privado em *Security → Advisories*.
- **Falhou sem alerta:** o log diz o motivo (a aplicação não subiu, ou o ZAP não entrou logado).
- **Alarme falso:** registre a exceção, com motivo, em `.github/dast/excecoes.json`. A regra 10062 (cartão) não entra
  ali: se reprovou, o número não foi comprovado como trecho de UUID, e é preciso olhar a resposta.

## Dependabot

PR semanal com 7 dias de espera desde a publicação da versão. Cada PR é avaliado como qualquer outro: versão maior de JDK, Node ou Spring Boot é decisão de stack (issue e ADR), não atualização automática.

## Dono

O dono do repositório (ver `.github/CODEOWNERS`): decisões de release, de custo e de reativação da produção.

## Dívida registrada

- Não há alerta de queda: falta contratar um monitor externo e apontá-lo para `/actuator/health` ([deploy](deploy.md)).
- Restauração por cima do banco original não ensaiada (a restauração em serviço novo foi, em 23/12/2026).
