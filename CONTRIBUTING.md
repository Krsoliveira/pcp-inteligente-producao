# Como contribuir

Fluxo de trabalho do projeto. As decisões por trás dele estão no [ADR-0038](docs/adr/0038-fluxo-de-git-e-ci.md).

## Branches

| Branch | Papel |
|---|---|
| `main` | Produção. Só recebe a release (`develop` → `main`), por merge commit. |
| `develop` | Integração e **staging** (publicada no Railway a cada merge). Branch padrão do repositório. |
| `feat/<n>-<descricao>`, `fix/…`, `refactor/…`, `docs/…`, `test/…`, `chore/…`, `ci/…`, `style/…` | Uma tarefa. Nasce da `develop` **atualizada**, antes de alterar qualquer arquivo. `<n>` é o número da issue. |

As duas branches são protegidas: só entram por PR, com os checks verdes e a branch atualizada; ninguém faz push direto.

## Issues

Toda tarefa maior que trivial, todo bug e toda dívida técnica nasce numa issue (formulários em **New issue**): bug, funcionalidade ou tarefa técnica, com critérios de aceite "dado, quando, então". Labels: `tipo:*`, `prio:P0`–`P3`, `area:*` e, quando for o caso, `risco:alto` (plano aprovado antes de codar) e `precisa-spec` (funcionalidade média ou grande ganha spec em `docs/specs/`).

## Commits e PR

- Um commit por mudança lógica, em português: `tipo(escopo): o que mudou e por quê`. Ex.: `fix(segurança): configurar CORS por variável de ambiente`.
- PR para a `develop` com `Closes #<n>` no corpo (o template já pede) e título no mesmo padrão dos commits.
- **PR pequeno**: uma entrega, até ~400 linhas. Acima de 800 o CI bloqueia; exceção só com a label `pr-grande-justificado` e a razão no corpo. Migração, backend e frontend de uma funcionalidade grande vão em PRs separados. Refatoração vai separada de mudança de comportamento.
- Merge por **merge commit** (preserva os commits do PR).
- Nenhuma assinatura ou menção de ferramenta de IA no título, no corpo ou nos commits.

## Checks do CI (todos obrigatórios)

| Check | O que barra |
|---|---|
| Backend (Java) | `mvn -B verify`: build, Checkstyle, formato (Spotless), testes (Testcontainers), ArchUnit e a **catraca de cobertura do domínio** (mínimo em `backend/pom.xml`; ele só sobe) |
| Frontend (React) | lint (tipos e Oxlint), formato (Prettier), testes, build e `npm audit` |
| Higiene do PR | título, assinatura de IA, tamanho, **migração existente alterada** e **contrato da API quebrado** (oasdiff) |
| SAST (Semgrep), CodeQL, Gitleaks, Trivy (dependências e imagens) | vulnerabilidade, segredo e CVE com correção |
| IaC (Terraform) | formato, validação e testes do Terraform, e configuração insegura de risco alto ou crítico ([ADR-0039](docs/adr/0039-demonstracao-no-gcp-com-terraform.md)) |
| DAST passivo (ZAP) | alerta médio ou alto na aplicação rodando; exceção com motivo em `.github/dast/excecoes.json` ([ADR-0040](docs/adr/0040-dast-com-zap-em-ambiente-descartavel.md)) |

## Antes de abrir o PR

```bash
cd backend && mvn -B verify          # precisa do Docker Desktop ligado
cd frontend && npm run lint && npm run format:check && npm test && npm run build && npm audit --audit-level=high
```

- **Fora do formato?** `cd backend && mvn spotless:apply` ou `cd frontend && npm run format` corrige ([ADR-0052](docs/adr/0052-formatador-automatico.md)). Se o Prettier ainda reclamar, rode de novo: alguns trechos só estabilizam na segunda vez.
- **`git blame` sem os commits de formatação:** `git config blame.ignoreRevsFile .git-blame-ignore-revs`, uma vez em cada clone. O GitHub já lê o arquivo sozinho.

- **Mudou a API?** Atualize o contrato versionado e revise o diff:
  `cd backend && mvn -Dtest=ContratoDaApiTest -Dcontrato.atualizar=true test`.
  O contrato `/api/v1` só cresce; remover ou renomear campo ou rota exige uma `/v2`.
- **Mudou o schema?** Migração **nova** (`V<n>__descricao.sql`); nunca edite uma existente.
- **Endpoint novo?** Permissão no catálogo `Permissao`, `@PreAuthorize` e teste de 401, 403 e 200.
- **Mutação nova?** Passa pela `ExecucaoAuditada` (assinatura e trilha de auditoria).

## Definição de pronto

Build, lint e testes rodados e com o resultado no PR; testado no **staging** depois do merge; documentação, spec e ADR atualizados no mesmo PR quando o comportamento muda.

## Release

Feita pelo dono do projeto: PR de `release/AAAA-MM-DD` (cópia da `develop`) para a `main`, por merge commit, e depois a tag `vX.Y.Z`, que publica a GitHub Release com as SBOMs. No PR, o `Container scan` já confere que a SBOM é gerada e não sai vazia. Procedimento e rollback no [runbook](docs/runbook.md).
