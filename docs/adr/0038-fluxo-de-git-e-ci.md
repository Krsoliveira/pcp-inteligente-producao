# ADR-0038: Fluxo de Git, barreiras do CI e ambientes

- **Status**: Aceito
- **Data**: 2026-12-07

## Contexto

As regras globais do dono passaram a exigir:
- um fluxo padrão para os projetos no GitHub, com `main` em produção e `develop` em staging;
- issues e PRs com template e PRs pequenos;
- um CI que barre automaticamente o que hoje só existe como regra escrita: a migração imutável, o contrato que só cresce, a cobertura do domínio, a ausência de assinatura de IA e as Actions fixadas por SHA.

O projeto já tinha `main` e `develop`, scanners no CI e rulesets. Faltava, porém:
- a barreira automática para essas regras;
- um ambiente de staging, porque a `develop` não era publicada em lugar nenhum;
- o registro de duas decisões que divergem do padrão das regras globais.

## Decisão

- **Branches**:
  - `main` é a produção e recebe só releases (`release/AAAA-MM-DD` → `main`);
  - `develop` é a integração e o staging, e é a branch padrão do repositório;
  - cada tarefa tem uma branch `feat/<n>-<descricao>` (ou `fix/`, `docs/`…) que sai da `develop` atualizada, com `<n>` sendo o número da issue.
- **Merge commit**, e não squash, nas duas branches. É um desvio consciente do padrão global, que é squash: o histórico granular de commits é vitrine do portfólio. A release vai por uma branch própria porque o "apagar branch ao mergear" já apagou a `develop` uma vez.
- **Rulesets** na `main` e na `develop`:
  - PR obrigatório, com branch atualizada (strict) e sem bypass;
  - 12 checks obrigatórios: Backend, Frontend, Semgrep, CodeQL (java e javascript), Gitleaks, Trivy (dependências e as duas imagens), Higiene do PR e, desde 2026-12-22, IaC (Terraform), do [ADR-0039](0039-demonstracao-no-gcp-com-terraform.md), e DAST passivo (ZAP), do [ADR-0040](0040-dast-com-zap-em-ambiente-descartavel.md).
- **Higiene do PR**, um workflow próprio que reprova o PR quando:
  - o título não segue Conventional Commits;
  - há assinatura de ferramenta de IA no título, no corpo ou nos commits;
  - o PR passa de 800 linhas sem a label `pr-grande-justificado` (de 400 a 800 é só aviso; a release fica fora; o lockfile e o contrato gerado não contam);
  - uma migração existente foi alterada ou apagada;
  - o contrato da API foi quebrado.
- **Contrato da API**:
  - o `docs/api/openapi.json` é versionado e gerado pelo `ContratoDaApiTest`, que reprova o build se o arquivo estiver defasado;
  - o oasdiff compara o contrato com o da base. Roda pelo binário oficial, com versão e sha256 fixos, e não pela action: a action, por padrão, envia a especificação a um serviço externo;
  - a remoção de campo da resposta é tratada como erro (`docs/api/oasdiff-niveis.txt`), porque o springdoc não marca os campos de resposta como obrigatórios.
- **Catraca de cobertura** (JaCoCo) só no pacote de domínio, com o mínimo no `pom.xml` (linhas 0,97 e ramos 0,86). O mínimo sobe quando a cobertura sobe e nunca desce.
- **Actions fixadas por SHA**, com a versão no comentário, e `permissions` mínimas por job.
- **Dependabot** com 7 dias de espera desde a publicação da versão e atualização de segurança automática ligada. Versão maior de JDK, Node ou Spring Boot é decisão de stack e não atualização de rotina.
- **Ambientes**:
  - staging no Railway, publicado da `develop`, com banco, segredos e administrador próprios;
  - produção **desligada** por decisão do dono (custo), com backup manual. Enquanto ela estiver desligada não há release para a `main`.
  - A operação está no [runbook](../runbook.md); o fluxo de quem contribui, no [CONTRIBUTING](../../CONTRIBUTING.md).

## Alternativas consideradas

| Alternativa | Por que foi descartada |
|---|---|
| Squash merge (padrão global) | Perde os commits granulares que contam a evolução do projeto |
| oasdiff pela action oficial | Envia a especificação a um serviço externo por padrão; o binário com sha256 fixo faz o mesmo localmente |
| Catraca de cobertura no projeto inteiro | Infraestrutura e configuração inflariam ou mascarariam o número; a regra de negócio está no domínio |
| Manter a produção no ar e criar o staging ao lado | Custo dobrado sem usuário real hoje; a produção volta pelo runbook quando houver motivo |

## Consequências

- **Positivas**: as regras escritas viraram barreiras que reprovam o PR; toda mudança passa pelo staging antes da produção; quebra de contrato e migração editada não chegam à `develop`.
- **Negativas / riscos**:
  - mais checks por PR (cerca de 10 min de CI);
  - um PR grande de verdade precisa da label e de justificativa;
  - mudança intencional de contrato exige atualizar o `openapi.json` e, se quebrar, uma `/v2`;
  - com a produção desligada, o sistema só existe no staging.
