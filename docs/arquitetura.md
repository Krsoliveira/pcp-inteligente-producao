# Arquitetura

Como o sistema está organizado hoje. O **porquê** de cada decisão está nos [ADRs](README.md#índice-de-adrs), e as regras
de cada funcionalidade, nas [specs](specs/).

## Visão de contexto

```mermaid
flowchart LR
    U((Usuário)) -->|HTTPS| N[Nginx<br/>serve a aplicação React]
    N -->|/api · JSON + JWT| BE[API<br/>Spring Boot]
    BE --> DB[(PostgreSQL)]
```

No ar, o navegador só fala com o Nginx, que entrega a aplicação React e repassa `/api` para o backend; no
desenvolvimento, o Vite faz esse papel. O PostgreSQL é o único
lugar com estado: a API não guarda nada entre requisições além dos contadores do limite de tentativas. Redis, RabbitMQ,
OpenAI, SAP e Power BI ainda **não** fazem parte do sistema; veja [o que está planejado](#planejado).

## Clean Architecture no backend

O código fica em três camadas, e a dependência aponta **sempre para dentro**: o banco conhece o domínio, mas o domínio
não conhece o banco ([ADR-0001](adr/0001-clean-architecture-ddd.md)).

```mermaid
flowchart TD
    subgraph Infraestrutura["infrastructure/ — detalhes técnicos"]
        SEG[security<br/>filtros, JWT, limites]
        WEB[web<br/>controllers e DTOs]
        JPA[persistence<br/>adaptadores JPA]
    end
    subgraph Aplicacao["application/ — casos de uso"]
        UC[um por ação, ex.: CriarOrdemProducao]
    end
    subgraph Dominio["domain/ — regras de negócio"]
        ENT[Entidades e objetos de valor]
        PORTS[Portas: interfaces dos repositórios]
    end
    SEG --> WEB
    WEB --> UC
    UC --> ENT
    UC --> PORTS
    JPA -. implementa .-> PORTS
```

| Camada | Contém | Regra |
|---|---|---|
| `domain/` | Entidades, objetos de valor, regras e portas | Java puro, sem framework |
| `application/` | Casos de uso e as portas de transação e de usuário atual | Depende só do domínio, sem framework |
| `infrastructure/` | Controllers, segurança, JPA, configuração e carga de demonstração | Implementa as portas |

**Porta** é a interface em que o núcleo declara o que precisa. Exemplo: `OrdemProducaoRepository` fica no domínio, e quem
a implementa com JPA fica em `infrastructure/persistence`. Nos testes de caso de uso, entra uma versão em memória.

Essas regras não dependem de disciplina: o
[`ArquiteturaTest`](../backend/src/test/java/com/krsoliveira/pcp/arquitetura/ArquiteturaTest.java) reprova o build quando
uma camada conhece o que não devia.

## Fluxo de uma requisição

Exemplo: criar uma ordem de produção.

```mermaid
sequenceDiagram
    participant F as Frontend
    participant S as Filtros de segurança
    participant C as Controller
    participant U as CriarOrdemProducao
    participant D as Domínio
    participant B as PostgreSQL

    F->>S: POST /api/v1/ordens-producao + JWT
    S->>B: usuário, sessão e permissões atuais
    S->>C: usuário identificado
    C->>C: confere o formato e a permissão ORDEM_CRIAR
    C->>U: executa o comando
    Note over U,B: uma transação
    U->>B: versão da lista em uso? centro ativo?
    U->>D: OrdemProducao.criar(...)
    U->>B: grava a ordem
    U->>B: grava os consumos previstos pela lista técnica
    U->>B: grava o evento de auditoria
    U-->>C: ordem criada
    C-->>F: 201 Created + Location
```

- **Tudo ou nada:** a ordem, os consumos previstos e a auditoria entram na mesma transação (`ExecucaoAuditada`). Se um
  falha, nada é gravado.
- **Erros** saem em Problem Details (RFC 9457): 400 para formato inválido, 401 sem login, 403 sem permissão, 404 quando
  não existe, 409 para conflito e 422 para regra de negócio.

## Módulos

Cada módulo é uma pasta em `domain/`, em `application/` ou nas duas; `comum` guarda o que todos usam.

| Módulo | O que faz | Decisões e regras |
|---|---|---|
| `material` | Cadastro de materiais e estoque mínimo | [ADR-0007](adr/0007-modelo-material-lista-tecnica-lote.md), [ADR-0037](adr/0037-unidade-de-medida-padronizada.md), [spec do estoque mínimo](specs/2026-12-estoque-minimo.md) |
| `lista` | Listas técnicas com versões e quantidade base | [ADR-0019](adr/0019-versoes-de-lista-tecnica.md), [ADR-0027](adr/0027-quantidade-base-da-lista-tecnica.md) |
| `ordem` | Ordens de produção, tipos de ordem e código automático | [ADR-0024](adr/0024-tipo-de-ordem-conversao.md), [ADR-0042](adr/0042-codigo-automatico-da-ordem.md) |
| `centro` | Centros de trabalho | [ADR-0043](adr/0043-centro-de-trabalho-ligado-pelo-nome.md) |
| `consumo` | Consumo previsto e realizado, lançamento por ordem e estorno | [ADR-0026](adr/0026-lancamento-de-consumo-por-ordem.md), [ADR-0041](adr/0041-estorno-de-consumo.md) |
| `lote` | Lotes, vencimento, genealogia e etiqueta com QR | [ADR-0011](adr/0011-rastreabilidade-e-auditoria.md), [ADR-0028](adr/0028-etiqueta-do-lote-com-qr-code.md), [ADR-0044](adr/0044-vencimento-do-lote-calculado-na-consulta.md) |
| `estoque` | Saldo por material, calculado a partir dos lotes | [ADR-0012](adr/0012-suprimentos-nota-fiscal-estoque.md) |
| `notafiscal` | Entrada de nota de compra, que gera os lotes | [ADR-0010](adr/0010-entrada-de-material-por-compra.md), [ADR-0012](adr/0012-suprimentos-nota-fiscal-estoque.md) |
| `fornecedor` | Cadastro de fornecedores | [ADR-0050](adr/0050-fornecedor-ligado-pelo-nome.md) |
| `dashboard` | Indicadores que abrem a consulta por trás do número | [ADR-0022](adr/0022-dashboard-acionavel.md) |
| `relatorio` | Consumo de ordens por período | [ADR-0023](adr/0023-relatorios-consumo-de-ordens.md) |
| `layout` | Layouts salvos para exportar PDF | [ADR-0048](adr/0048-pdf-gerado-no-navegador.md), [spec](specs/2026-12-exportar-pdf-com-layouts.md) |
| `acesso`, `auth`, `usuario` | Login, perfis, permissões e senha | [ADR-0020](adr/0020-controle-de-acesso-por-perfil.md), [ADR-0021](adr/0021-troca-de-senha-no-primeiro-acesso.md), [ADR-0046](adr/0046-sessao-unica-por-usuario.md) |
| `auditoria` | Trilha de quem fez o quê | [ADR-0011](adr/0011-rastreabilidade-e-auditoria.md) |

O modelo de dados está no [README](../README.md#modelo-de-domínio).

## Segurança

- **Login:** JWT no cabeçalho `Authorization`, com uma sessão por usuário
  ([ADR-0005](adr/0005-autenticacao-jwt.md), [ADR-0046](adr/0046-sessao-unica-por-usuario.md)).
- **Permissão:** conferida no servidor em cada ação. As permissões vêm do banco a cada requisição, e não do token, então
  uma mudança de perfil vale na hora ([ADR-0020](adr/0020-controle-de-acesso-por-perfil.md)). O frontend só esconde o que
  a pessoa não pode usar.
- **Borda:** limite de tentativas e de tamanho do corpo ([ADR-0014](adr/0014-protecao-da-borda-http.md)).
- **Edição simultânea:** nos cadastros editáveis, a segunda pessoa a salvar é avisada em vez de apagar a mudança da primeira
  ([ADR-0034](adr/0034-bloqueio-otimista-na-edicao.md)).
- **Logs:** segurança, atividade e desempenho, com identificador por requisição
  ([ADR-0035](adr/0035-logs-de-seguranca-e-desempenho.md)).

## Frontend

React com TypeScript e Material UI. O que vem da API fica no **TanStack Query**; o **Zustand** guarda só a sessão. Filtros
de pesquisa ficam no endereço da página, para o link abrir a mesma consulta. Os gráficos usam ECharts, e o PDF é gerado no
navegador. Padrões de tela: [design system](design-system.md).

## Testes

| Tipo | Ferramenta | O que cobre |
|---|---|---|
| Domínio e casos de uso | JUnit 5, sem Spring | Regras de negócio; a cobertura do domínio tem mínimo no CI |
| API | Testcontainers com PostgreSQL real | Contrato, permissões, transação e concorrência |
| Arquitetura | ArchUnit | Direção das dependências entre camadas |
| Telas | Vitest e Testing Library ([ADR-0017](adr/0017-testes-do-frontend-com-vitest.md)) | Comportamento visto pelo usuário |
| Segurança | CodeQL, Semgrep, Trivy, ZAP e Gitleaks no CI ([ADR-0038](adr/0038-fluxo-de-git-e-ci.md), [ADR-0040](adr/0040-dast-com-zap-em-ambiente-descartavel.md)) | Código, dependências, imagens, aplicação no ar e segredos |

## Ambientes

| Ambiente | Onde | Detalhes |
|---|---|---|
| Local | Docker Compose, Maven e Vite | [Como rodar](../README.md#como-rodar) |
| Staging e produção | Railway, com banco e segredos próprios em cada um | Situação atual no [runbook](runbook.md); montagem em [deploy](deploy.md) |
| Demonstração | Google Cloud com Terraform, criada sob demanda | [ADR-0039](adr/0039-demonstracao-no-gcp-com-terraform.md), [evidências](demonstracao-gcp.md) |

### Infraestrutura local

`docker compose up -d`, na raiz do projeto, sobe:

| Serviço | Porta no computador | Uso |
|---|---|---|
| PostgreSQL 18 | `5433`, para não conflitar com um PostgreSQL instalado na 5432 | Banco de dados |
| Redis 7 | `6379` | Reservado: a aplicação ainda não usa |
| RabbitMQ 3 | `5672` e `15672` (administração) | Reservado: a aplicação ainda não usa |

As credenciais ficam no `.env`, copiado de `.env.example`, que não entra no Git.

## Planejado

Nada desta tabela existe no código da aplicação.

| Item | Para quê |
|---|---|
| RabbitMQ | Eventos entre módulos ([ADR-0002](adr/0002-rabbitmq-mensageria.md)) |
| OpenAI | Análises com IA, atrás de uma porta que permite trocar o provedor ([ADR-0003](adr/0003-openai-provedor-ia.md)) |
| Redis | Cache de respostas frequentes |
| SAP e Power BI | Integrações simuladas |

## Convenções

- **Idioma:** domínio e documentação em português (`OrdemProducao`); termos técnicos consagrados em inglês (`Repository`).
- **Banco:** mudança de schema só por migração Flyway nova; a aplicada nunca é editada.
- **Contrato:** `/api/v1` só cresce; a exceção para contrato errado está no
  [ADR-0045](adr/0045-correcao-de-contrato-errado.md).
- **Commits, branches e PRs:** [CONTRIBUTING](../CONTRIBUTING.md).
