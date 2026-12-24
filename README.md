<div align="center">

# 🏭 PCP Inteligente

**Plataforma de Planejamento e Controle da Produção com rastreabilidade de ponta a ponta**

Do recebimento da matéria-prima ao lote do produto acabado — com lista técnica versionada,
consumo real × planejado e base de dados preparada para análise com IA.

[![CI](https://github.com/Krsoliveira/pcp-inteligente-producao/actions/workflows/ci.yml/badge.svg)](https://github.com/Krsoliveira/pcp-inteligente-producao/actions/workflows/ci.yml)
![Java](https://img.shields.io/badge/Java-25-ED8B00?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-4.2-6DB33F?logo=springboot&logoColor=white)
![React](https://img.shields.io/badge/React-19-61DAFB?logo=react&logoColor=black)
![TypeScript](https://img.shields.io/badge/TypeScript-7-3178C6?logo=typescript&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-18-4169E1?logo=postgresql&logoColor=white)
![Terraform](https://img.shields.io/badge/Terraform-1.17-844FBA?logo=terraform&logoColor=white)
![Google Cloud](https://img.shields.io/badge/Google_Cloud-Compute_Engine-4285F4?logo=googlecloud&logoColor=white)

<img src="docs/imagens/dashboard-2026-12.png" alt="Dashboard com indicadores clicáveis e o painel Precisa de atenção: ordens atrasadas, lotes vencendo e consumos com desvio" width="900">

</div>

---

## Sobre o projeto

Times de **PCP (Planejamento e Controle da Produção)** decidem *o que* produzir, *quanto*,
*quando* e *com quais recursos* — e, na prática, fazem isso com planilhas desconectadas e
pouca visibilidade de atrasos e perdas.

Este projeto modela o núcleo desse processo como um sistema real faria: materiais e
**listas técnicas (BOM) versionadas**, ordens de produção com **máquina de estados**,
**consumo de material com desvio justificado** e **lotes rastreáveis** — da nota fiscal do
fornecedor até o lote do produto acabado. É a base de dados sobre a qual o módulo de IA
(previsão de demanda e análise de atrasos) está sendo construído.

> Projeto de portfólio que une experiência em PCP, auditoria e engenharia de software.

## Destaques técnicos

| | |
|---|---|
| 🧱 **Clean Architecture + DDD** | Domínio em Java puro (sem Spring/JPA), portas e adaptadores, casos de uso explícitos. Regras de negócio vivem nas entidades — é impossível levar uma ordem a um estado inválido. |
| 🔁 **Regras de negócio reais** | BOM multinível com várias versões em uso e quantidade base (receita "por 100 kg"), conclusão de ordem bloqueada sem consumos registrados e justificados, produto acabado só consumido em ordem de **Conversão**, lançamento de consumo **tudo ou nada** numa transação, lote com origem única (produção **ou** compra) garantida no banco. |
| 🔎 **Auditoria** | Todo registro assinado (quem criou/alterou e quando) e trilha de eventos **imutável** — um trigger no PostgreSQL bloqueia `UPDATE`, `DELETE` e `TRUNCATE`. Ação e evento gravados na mesma transação. |
| 🔐 **Segurança** | JWT + BCrypt, com **uma sessão por conta** (o login novo encerra a anterior); **controle de acesso por perfis e permissões** (o servidor confere cada requisição; "só se concede o que se tem"); troca de senha obrigatória no primeiro acesso; autocadastro nunca concede privilégio; rate limiting por IP, limite de corpo e CORS restrito; credenciais do administrador só em variáveis de ambiente; erros no padrão RFC 9457. |
| 🧪 **Qualidade** | Mais de 1.600 testes automáticos: backend com unidade + integração com **Testcontainers** (PostgreSQL real, mais de 980) e frontend com **Vitest + Testing Library** (mais de 620). Um teste carrega o dataset inteiro e valida as invariantes do domínio; outro força a falha na última linha de um lançamento e prova que nada foi gravado. |
| 🛡️ **DevSecOps** | CI com CodeQL, Semgrep, Gitleaks, Trivy, OWASP Dependency-Check (job próprio) e `npm audit`; **DAST** com o ZAP na aplicação rodando ([ADR-0040](docs/adr/0040-dast-com-zap-em-ambiente-descartavel.md)); Dependabot semanal; **SBOM** em CycloneDX ([onde encontrar](#sbom)). |
| 📊 **Engenharia de dados** | Gerador Python determinístico (pipeline load → transform → validate → export) com sazonalidade, gargalos e desvios — sinal real para a IA. Datas ancoradas no dia da carga. |
| 📝 **Decisões documentadas** | [Mais de 40 ADRs](docs/README.md#índice-de-adrs) registram o *porquê* de cada escolha de arquitetura. |

## Funcionalidades

- **Materiais** — produto acabado, semiacabado e matéria-prima, com código de 9 dígitos gerado na faixa do tipo (`103.000.001`, `105…`, `110…`).
- **Listas técnicas (BOM)** — várias versões em uso por material, com escolha da versão ao criar a ordem,
  comparação entre versões (por unidade produzida) e cópia de uma versão para criar a próxima. Cada versão
  tem a sua **quantidade base**: "80 kg de pigmento para 100 kg de tinta" é escrito assim, sem frações.
- **Ordens de produção** — ciclo `Planejada → Liberada → Em produção → Concluída`, com
  consumo projetado automaticamente a partir da BOM (item ÷ base × quantidade da ordem). Produto acabado
  nunca é componente de outro acabado: só pode ser consumido numa ordem do tipo **Conversão**, que gera semiacabado.
- **Código automático da ordem** — gerado a partir da sigla do tipo (`PRD-000001`), com uma sequência por sigla. Criações
  simultâneas nunca recebem o mesmo número.
- **Edição da ordem** — permitida só enquanto ela está planejada; se duas pessoas editam ao mesmo tempo, a segunda é
  avisada em vez de apagar a alteração da primeira.
- **Centros de trabalho** — cadastro com histórico. Ordem nova só aceita centro ativo; desativar um centro não mexe nas
  ordens que já existem.
- **Fornecedores** — cadastro com CNPJ opcional, numérico ou alfanumérico, e histórico. Nota nova só aceita fornecedor
  ativo; mudar o nome vale também para as notas e os lotes antigos.
- **Lançamento de consumo** — uma tela por ordem com todos os componentes, os lotes de onde cada um saiu
  (sugestão FEFO) e a justificativa de cada desvio. Tudo é gravado de uma vez: se uma linha for recusada,
  nada é lançado. Item fora da lista entra com justificativa e permissão própria.
- **Consumo de materiais** — planejado × consumido; todo desvio exige justificativa, registrada em nome do usuário logado.
- **Estorno de consumo** — desfaz um consumo lançado por engano, com motivo obrigatório: cada lote recebe de volta o que
  saiu dele, a linha volta a pendente e a trilha guarda quem, quando e por quê.
- **Entrada de notas** — nota fiscal de compra com vários itens; cada item vira um lote de
  matéria-prima com o lote do fornecedor. A mesma nota ou o mesmo lote não entram duas vezes. O fornecedor
  é escolhido entre os cadastrados e, se faltar, cadastrado ali mesmo.
- **Estoque** — posição por material calculada a partir dos lotes (disponível, indisponível,
  próximo vencimento), com os lotes de cada material, alerta de vencimento e estoque mínimo
  opcional por material.
- **Lotes rastreáveis** — de compra (lote do fornecedor, ligado à nota) ou de produção
  (`AAMMDD` + sequência do dia, ex.: `2610030001`), com saldo e validade;
  a lista de lotes filtra os que vencem em até 30 dias.
- **Genealogia de lotes** — todo consumo informa de quais lotes saiu (sugestão FEFO); do
  produto acabado chega-se à nota fiscal da matéria-prima e, do lote comprado, a todas as
  ordens e lotes que o usaram. Consumos simultâneos não ultrapassam o saldo (bloqueio de linha).
- **Rastreabilidade** — cada registro mostra quem criou, quem alterou e quando; a trilha de
  auditoria (`GET /api/v1/auditoria/eventos`) filtra por entidade, registro, usuário, ação e período.
- **Consulta nas listagens** — primeiro um filtro simples no banco (com período, onde faz sentido) e,
  nos resultados, filtro e ordenação por coluna no cabeçalho, como numa planilha; paginação "página X de Y".
- **Dashboard acionável** — cada número abre a lista de ordens que o originou; aderência ao prazo
  (pelo instante em que a ordem foi concluída no sistema), fila de produção, entregas por mês e atrasos
  por centro de trabalho. O painel **Precisa de atenção** traz as ordens mais atrasadas, os lotes que
  vencem em até 30 dias e os consumos com desvio de 5% ou mais, cada um com o total e a lista completa.
- **Relatório de consumo de ordens** — por período do fim planejado: cada ordem concluída com seus
  componentes, planejado, consumido e desvio, com filtro e ordenação por coluna.
- **Controle de acesso** — cada usuário tem um perfil, e o perfil é um conjunto de permissões por área.
  O Administrador cria perfis e usuários; quem gerencia só concede o que ele mesmo tem; menus, telas e
  API respeitam as permissões. Quem se cadastra sozinho entra como Visualizador (só consulta); em produção o cadastro público fica desligado (ADR-0031).
- **Senhas** — o usuário criado por um gestor entra com senha provisória e é obrigado a trocá-la antes de
  usar o sistema; há "Alterar minha senha" no menu e "Redefinir senha" para o gestor. Nenhuma senha
  aparece na trilha de auditoria.

## Onde ver funcionando

| Onde | Situação |
|---|---|
| [Demonstração no GCP](docs/demonstracao-gcp.md) | Telas, recursos criados e verificações da subida de 22/12/2026. Não precisa de conta |
| [Staging](https://frontend-staging-7ed9c118.up.railway.app) | No ar, atualizado a cada merge na `develop`. A entrada exige uma conta criada por um gestor |
| Produção | Desligada, para não gerar custo. Como religar está no [runbook](docs/runbook.md) |
| No seu computador | [Como rodar](#como-rodar), com dados fictícios já prontos |

## Telas

<table>
  <tr>
    <td width="50%"><img src="docs/imagens/lancamento-consumo-2026-12.png" alt="Lançamento de consumo com lotes e justificativa de desvio"><br><sub><b>Lançamento de consumo</b> — todos os componentes, lotes (FEFO) e desvio justificado, tudo ou nada</sub></td>
    <td width="50%"><img src="docs/imagens/relatorio-consumo-2026-12.png" alt="Relatório de consumo de ordens por período"><br><sub><b>Relatório de consumo</b> — planejado × consumido por ordem e componente</sub></td>
  </tr>
  <tr>
    <td width="50%"><img src="docs/imagens/ordem-detalhe-2026-12.png" alt="Detalhe da ordem com BOM, consumo e lote"><br><sub><b>Ordem de produção</b> — BOM utilizada, consumo e lote gerado</sub></td>
    <td width="50%"><img src="docs/imagens/listas-tecnicas-2026-12.png" alt="Listas técnicas versionadas"><br><sub><b>Listas técnicas</b> — versões em uso e obsoletas por material</sub></td>
  </tr>
  <tr>
    <td width="50%"><img src="docs/imagens/entrada-notas-2026-12.png" alt="Entrada de nota fiscal com itens"><br><sub><b>Entrada de notas</b> — nota fiscal com vários itens; cada item vira um lote</sub></td>
    <td width="50%"><img src="docs/imagens/estoque-2026-12.png" alt="Estoque por material"><br><sub><b>Estoque</b> — saldo por material, com filtro e ordenação por coluna</sub></td>
  </tr>
  <tr>
    <td width="50%"><img src="docs/imagens/perfil-permissoes-2026-12.png" alt="Catálogo de permissões ao criar um perfil de acesso"><br><sub><b>Perfis de acesso</b> — permissões por área; só se marca o que se possui</sub></td>
    <td width="50%"><img src="docs/imagens/centros-de-trabalho-2026-12.png" alt="Cadastro de centros de trabalho"><br><sub><b>Centros de trabalho</b> — cadastro com situação e histórico</sub></td>
  </tr>
</table>

## Arquitetura

A dependência aponta **sempre para dentro**: o domínio não conhece banco, web nem framework.

```mermaid
flowchart LR
    subgraph Frontend["Frontend — React + TypeScript"]
        UI[Páginas / MUI] --> RQ[React Query]
    end
    subgraph Backend["Backend — Spring Boot"]
        direction TB
        WEB[infrastructure/web<br/>Controllers + DTOs] --> APP[application<br/>Casos de uso]
        APP --> DOM[domain<br/>Entidades + regras + portas]
        JPA[infrastructure/persistence<br/>Adaptadores JPA] -. implementa .-> DOM
    end
    RQ -->|HTTPS · JSON · JWT| WEB
    JPA --> DB[(PostgreSQL 18<br/>migrações Flyway)]
```

### Modelo de domínio

```mermaid
erDiagram
    MATERIAL ||--o{ LISTA_TECNICA : "possui versões"
    LISTA_TECNICA ||--|{ ITEM_LISTA_TECNICA : "componentes"
    MATERIAL ||--o{ ITEM_LISTA_TECNICA : "é componente"
    MATERIAL ||--o{ ORDEM_PRODUCAO : "é fabricado por"
    LISTA_TECNICA ||--o{ ORDEM_PRODUCAO : "receita usada"
    CENTRO_TRABALHO ||--o{ ORDEM_PRODUCAO : "executa"
    ORDEM_PRODUCAO ||--|{ CONSUMO_MATERIAL : "consome"
    ORDEM_PRODUCAO ||--o| LOTE : "gera (produção)"
    MATERIAL ||--o{ LOTE : "rastreado em"
    CONSUMO_MATERIAL ||--o{ ALOCACAO_LOTE : "saiu de"
    LOTE ||--o{ ALOCACAO_LOTE : "usado em"
```

Detalhes em [docs/arquitetura.md](docs/arquitetura.md).

## Deploy no GCP com Terraform

A aplicação completa sobe no Google Cloud a partir do código em [`infra/terraform`](infra/terraform/README.md). É um
ambiente **sob demanda**: criado para demonstrar e destruído em seguida, com custo perto de zero.
**[Evidências da subida de 22/12/2026](docs/demonstracao-gcp.md)**, com telas, recursos criados e verificações.

```mermaid
flowchart LR
    GH[GitHub Actions<br/>build + varredura] -->|credencial temporária,<br/>sem chave| AR[(Artifact Registry)]
    U((Usuário)) -->|HTTPS| C
    subgraph GCP["Google Cloud, criado pelo Terraform"]
        AR --> VM
        SM[Secret Manager] -->|senha do administrador| VM
        subgraph VM["Compute Engine e2-micro"]
            C[Caddy] --> N[Nginx + React] --> B[Spring Boot] --> D[(PostgreSQL)]
        end
    end
```

- **Segredos fora do Terraform:** nenhum valor passa pelo estado nem pelos metadados da instância.
- **Exposição mínima:** só 80 e 443 abertas ao público; SSH pelo IAP, com login do Google.
- **Infraestrutura testada:** formato, validação, `terraform test` e varredura de configuração em cada PR.
- **Custo sob controle:** instância do nível gratuito e alerta de orçamento, com a decisão no
  [ADR-0039](docs/adr/0039-demonstracao-no-gcp-com-terraform.md).

<img src="docs/imagens/gcp-dashboard-2026-12.png" alt="Dashboard do PCP aberto no endereço da instância do GCP" width="800">

## Stack

| Camada | Tecnologias |
|---|---|
| **Backend** | Java 25, Spring Boot 4.2, Spring Security, JPA/Hibernate, Flyway, Bean Validation, springdoc-openapi (Swagger) |
| **Frontend** | React 19, TypeScript, Vite, Material UI 9, TanStack Query, Zustand, ECharts |
| **Dados** | PostgreSQL 18, gerador Python (biblioteca padrão) |
| **Testes** | JUnit 5, AssertJ, Testcontainers (backend); Vitest, Testing Library (frontend) |
| **DevOps** | Docker Compose, GitHub Actions, Dependabot, Terraform, Google Cloud |

## Como rodar

**Pré-requisitos:** Docker Desktop, JDK 25, Maven e Node.js 26, o mesmo do CI e da imagem (o 24.15+ também serve).

```bash
# 1. Infraestrutura
cp .env.example .env
docker compose up -d

# 2. Backend — API em http://localhost:8080 · Swagger em /swagger-ui.html
#    Sem usuário não se entra: defina o administrador inicial (veja abaixo) antes de subir.
cd backend
mvn spring-boot:run -Dspring-boot.run.profiles=dev,seed   # "seed" carrega o dataset (só em banco vazio)

# 3. Frontend — http://localhost:3000
cd ../frontend
npm install
npm run dev
```

Entre com o administrador inicial. Quem usar **Criar conta** entra como Visualizador (só consulta) até um
gestor lhe dar outro perfil.

**Hook de pre-commit** (lint, Checkstyle, formato e varredura de segredos): `git config core.hooksPath .githooks`, uma vez em cada clone.

**Testes:** `cd backend && mvn -B verify` (requer Docker com o daemon rodando, por causa do Testcontainers) e
`cd frontend && npm run lint && npm run format:check && npm test && npm run build`.

<details>
<summary><b>Usuário administrador inicial</b></summary>

A API cria um usuário com o perfil **Administrador** na inicialização a partir de variáveis de ambiente —
as credenciais nunca vão para o código nem para o Git. No PowerShell:

```powershell
$env:ADMIN_NOME  = "Seu Nome"
$env:ADMIN_EMAIL = "seu@email.com"
$env:ADMIN_SENHA = "uma-senha-forte"
mvn spring-boot:run "-Dspring-boot.run.profiles=dev,seed"
```

A senha deve ter no mínimo 8 caracteres; configuração incompleta impede a API de subir. O administrador
inicial não precisa trocar a senha, que vem do ambiente.

Idempotente: se o e-mail já existir, nada muda (nem a senha), e uma conta existente nunca é promovida.
Para **recuperar o acesso** quando o único Administrador esquece a senha, suba a API com um e-mail novo em
`ADMIN_EMAIL`: ela cria um segundo Administrador, que redefine a senha do primeiro pela tela de Usuários
(ver [ADR-0021](docs/adr/0021-troca-de-senha-no-primeiro-acesso.md)).
</details>

<details>
<summary><b>Portas e serviços locais</b></summary>

| Serviço | Endereço |
|---|---|
| API REST | <http://localhost:8080/api/v1> |
| Swagger UI | <http://localhost:8080/swagger-ui.html> (desligado em produção) |
| Frontend | <http://localhost:3000> |
| PostgreSQL | `localhost:5433` (host 5433 → container 5432) |

O `docker-compose.yml` também sobe Redis e RabbitMQ, reservados para as próximas fases.
</details>

## SBOM

A lista de componentes de software (SBOM, em CycloneDX) cobre a imagem do backend, a imagem do frontend e as dependências
do frontend, e é varrida de novo toda semana contra CVEs novas.

- **Com release:** anexada à [release](https://github.com/Krsoliveira/pcp-inteligente-producao/releases).
- **Antes da primeira release:** nos artefatos `sbom-backend` e `sbom-frontend` do último
  [CI da `develop`](https://github.com/Krsoliveira/pcp-inteligente-producao/actions/workflows/ci.yml?query=branch%3Adevelop+event%3Apush)
  (guardados por 90 dias; baixar exige login no GitHub).

## Estrutura

```
├── backend/     # Spring Boot — domain · application · infrastructure
├── frontend/    # React + TypeScript
├── data/        # Gerador do dataset sintético (Python)
├── docs/        # Visão, arquitetura, glossário, ADRs e imagens
├── infra/       # Terraform da demonstração no GCP (ADR-0039)
└── .github/     # CI (build, testes e segurança) e Dependabot
```

## Roadmap

| Fase | Entrega | Status |
|---|---|---|
| 0–4 | Fundação, API de ordens, autenticação JWT, dashboard, carga de dados | ✅ |
| 5a | Material + lista técnica (BOM) versionada | ✅ |
| 5b | Consumo de material, lotes, conclusão de ordem, dataset sintético, entrada de matéria-prima | ✅ |
| 5b+ | Rastreabilidade (auditoria e genealogia de lotes) e suprimentos (entrada de notas e estoque) | ✅ |
| 5b++ | Consulta em duas etapas, filtro e ordenação por coluna, versões de lista técnica, controle de acesso por perfis e troca de senha | ✅ |
| 5b+++ | Dashboard acionável, relatório de consumo, ordem de Conversão, lançamento de consumo por ordem e quantidade base da lista | ✅ |
| 5b++++ | Estorno de consumo, código automático e edição da ordem, centros de trabalho, sessão única e painel Precisa de atenção | ✅ |
| 5c | **Interface** — visual com sombras e brilho (neon) | 🔜 |
| 5d | **Módulo de IA** — previsão de demanda, análise de atrasos e recomendações | 🔜 |
| 6 | **Qualidade** — inspeção do lote após a produção (plano, laudo, aprovação ou reprova) | 🔜 |
| 7a | Deploy no Railway ([ADR-0013](docs/adr/0013-deploy-railway.md)) e demonstração no GCP com Terraform ([ADR-0039](docs/adr/0039-demonstracao-no-gcp-com-terraform.md)) | ✅ |
| 7b | Integrações simuladas (SAP, Power BI) | 🔜 |

Planejado para as próximas fases: cache com Redis e eventos com RabbitMQ (já provisionados no Docker
Compose, ainda sem consumidores). Backlog nas [issues do GitHub](https://github.com/Krsoliveira/pcp-inteligente-producao/issues).

## Documentação

- [Visão geral](docs/visao-geral.md) — problema, escopo e personas
- [Arquitetura](docs/arquitetura.md) — camadas, fluxos e convenções
- [Glossário](docs/glossario.md) — termos de PCP e técnicos
- [Design system](docs/design-system.md) — tokens, componentes e padrões de interface
- [ADRs](docs/README.md#índice-de-adrs) — registro das decisões de arquitetura
- [Runbook](docs/runbook.md) — ambientes, publicação, rollback e backup
- [Como contribuir](CONTRIBUTING.md) — branches, issues, PRs e checks do CI
- [Dados](data/README.md) — como o dataset sintético é gerado
- [Política de segurança](SECURITY.md) — como relatar uma vulnerabilidade em privado

---

<div align="center">
Desenvolvido por <a href="https://github.com/Krsoliveira">@Krsoliveira</a>
</div>
