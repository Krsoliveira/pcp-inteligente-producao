# Documentação — Plataforma Inteligente de PCP e Produção

Este diretório concentra toda a documentação do projeto. A regra é simples:
**nenhuma decisão relevante fica só na cabeça de alguém** — ela vira texto aqui.

## Mapa da documentação

| Documento | O que contém | Quando ler |
|---|---|---|
| [`visao-geral.md`](visao-geral.md) | Problema, objetivos, escopo e usuários | Antes de qualquer coisa |
| [`arquitetura.md`](arquitetura.md) | Camadas, fluxo de dados, diagramas e convenções | Antes de escrever ou revisar código |
| [`glossario.md`](glossario.md) | Termos de PCP e termos técnicos usados no projeto | Sempre que um termo for desconhecido |
| [`proximos-passos.md`](proximos-passos.md) | Aponta para o backlog nas issues do GitHub e lista as ideias ainda sem decisão | Ao retomar o trabalho |
| [`roteiro-de-testes.md`](roteiro-de-testes.md) | Roteiro de testes manuais: segurança, fluxo completo, desktop e celular, clareza e desempenho | Antes de uma entrega e nas rodadas de aceite |
| [`deploy.md`](deploy.md) | Montagem do Railway: serviços, variáveis, domínio | Ao criar ou recriar um ambiente |
| [`runbook.md`](runbook.md) | Operação: ambientes, deploy, release, rollback, backup, CI agendado | Ao publicar, desfazer ou investigar falha |
| [`demonstracao-gcp.md`](demonstracao-gcp.md) | Evidências da subida no GCP com Terraform | Ao mostrar o projeto |
| [`../CONTRIBUTING.md`](../CONTRIBUTING.md) | Fluxo de branches, issues, PR e checks do CI | Antes do primeiro PR |
| [`specs/`](specs/) | Especificações de funcionalidades: regras, critérios de aceite e perguntas em aberto | Antes de implementar a funcionalidade |
| [`adr/`](adr/) | ADRs — registros de decisões de arquitetura | Quando quiser saber *por que* algo é como é |

## O que é um ADR?

**ADR (Architecture Decision Record, ou "registro de decisão de arquitetura")** é um
arquivo curto que documenta uma decisão importante: qual era o contexto, o que foi
decidido, quais alternativas foram descartadas e quais as consequências.

É como a ata de uma reunião de obra: meses depois, qualquer pessoa entende por que a
fundação foi feita daquele jeito sem precisar perguntar a quem estava lá.

Regras dos ADRs deste projeto:

1. Numeração sequencial: `0001-`, `0002-`, ...
2. Um ADR nunca é editado depois de aceito — se a decisão mudar, cria-se um novo ADR
   que **substitui** o antigo (e o antigo ganha status `Substituído por ADR-XXXX`).
3. Todo ADR segue o [`adr/template.md`](adr/template.md).

## Índice de ADRs

| ADR | Título | Status |
|---|---|---|
| [0001](adr/0001-clean-architecture-ddd.md) | Clean Architecture + DDD no backend | Aceito |
| [0002](adr/0002-rabbitmq-mensageria.md) | RabbitMQ como mensageria | Aceito |
| [0003](adr/0003-openai-provedor-ia.md) | OpenAI como provedor de IA (com camada de abstração) | Aceito |
| [0004](adr/0004-render-hospedagem-backend.md) | Render como hospedagem do backend | Substituído por ADR-0013 |
| [0005](adr/0005-autenticacao-jwt.md) | Autenticação com JWT | Aceito |
| [0006](adr/0006-dataset-carga-inicial.md) | Dataset e estratégia de carga inicial | Substituído parcialmente por ADR-0009 |
| [0007](adr/0007-modelo-material-lista-tecnica-lote.md) | Material, Lista Técnica (BOM), Consumo e Lote | Aceito |
| [0008](adr/0008-banco-de-dados-provedor.md) | Banco de dados: PostgreSQL local e Neon em produção | Aceito |
| [0009](adr/0009-dataset-sintetico-modelo-expandido.md) | Dataset sintético para o modelo expandido | Aceito |
| [0010](adr/0010-entrada-de-material-por-compra.md) | Entrada de matéria-prima por compra gera lote | Aceito |
| [0011](adr/0011-rastreabilidade-e-auditoria.md) | Rastreabilidade e auditoria: assinatura, trilha de eventos e genealogia de lotes | Aceito |
| [0012](adr/0012-suprimentos-nota-fiscal-estoque.md) | Suprimentos: entrada de nota fiscal, estoque por material e padrões de código e lote | Aceito |
| [0013](adr/0013-deploy-railway.md) | Railway como plataforma de deploy | Aceito |
| [0014](adr/0014-protecao-da-borda-http.md) | Proteção da borda HTTP: rate limiting, IP do cliente e limite de corpo | Aceito |
| [0015](adr/0015-pesquisa-paginada-e-resumo-do-dashboard.md) | Pesquisa paginada de ordens e resumo do dashboard | Aceito |
| [0016](adr/0016-consulta-em-duas-etapas.md) | Consulta em duas etapas nas listagens | Aceito |
| [0017](adr/0017-testes-do-frontend-com-vitest.md) | Testes automáticos do frontend com Vitest e Testing Library | Aceito |
| [0018](adr/0018-filtro-e-ordenacao-por-coluna.md) | Filtro e ordenação por coluna no cabeçalho (estilo planilha) | Aceito |
| [0019](adr/0019-versoes-de-lista-tecnica.md) | Várias versões em uso por lista técnica, escolha na ordem e comparação | Aceito |
| [0020](adr/0020-controle-de-acesso-por-perfil.md) | Controle de acesso por perfis de permissões | Aceito |
| [0021](adr/0021-troca-de-senha-no-primeiro-acesso.md) | Troca de senha no primeiro acesso e redefinição pelo gestor | Aceito |
| [0022](adr/0022-dashboard-acionavel.md) | Dashboard acionável: indicadores que abrem a consulta e gráficos que dizem algo | Aceito |
| [0023](adr/0023-relatorios-consumo-de-ordens.md) | Relatórios: primeiro, o consumo de ordens por componente | Aceito |
| [0024](adr/0024-tipo-de-ordem-conversao.md) | Produto acabado só é consumido em ordem do tipo Conversão | Aceito |
| [0025](adr/0025-item-adicionado-ao-consumo.md) | Item adicionado ao consumo de uma ordem, fora da lista técnica | Aceito |
| [0026](adr/0026-lancamento-de-consumo-por-ordem.md) | Lançamento do consumo por ordem, com todos os componentes e tudo ou nada | Aceito |
| [0027](adr/0027-quantidade-base-da-lista-tecnica.md) | Quantidade base da lista técnica | Aceito |
| [0028](adr/0028-etiqueta-do-lote-com-qr-code.md) | Etiqueta do lote com QR code | Aceito |
| [0029](adr/0029-migracao-mui-6-para-9.md) | Migração do Material UI 6 para o 9 | Aceito |
| [0030](adr/0030-migracao-spring-boot-3-para-4.md) | Migração do Spring Boot 3.5 para o 4.1 | Aceito |
| [0031](adr/0031-autocadastro-desligado-em-producao.md) | Autocadastro desligado em produção | Aceito |
| [0032](adr/0032-oxlint-no-frontend.md) | Oxlint como linter do frontend | Aceito |
| [0033](adr/0033-deploy-railway-pro-com-nginx.md) | Deploy no Railway Pro, com o Nginx do frontend na frente da API | Aceito |
| [0034](adr/0034-bloqueio-otimista-na-edicao.md) | Bloqueio otimista na edição de perfil de acesso e tipo de ordem | Aceito |
| [0035](adr/0035-logs-de-seguranca-e-desempenho.md) | Logs de segurança, de atividade e de desempenho | Aceito |
| [0036](adr/0036-numero-legivel-da-lista-tecnica.md) | Número legível da lista técnica (LT-0001) | Aceito |
| [0037](adr/0037-unidade-de-medida-padronizada.md) | Unidade de medida padronizada em maiúsculas | Aceito |
| [0038](adr/0038-fluxo-de-git-e-ci.md) | Fluxo de Git, barreiras do CI e ambientes | Aceito |
| [0039](adr/0039-demonstracao-no-gcp-com-terraform.md) | Ambiente de demonstração no GCP com Terraform | Aceito |
| [0040](adr/0040-dast-com-zap-em-ambiente-descartavel.md) | DAST com o ZAP em ambiente descartável no CI | Aceito |
| [0041](adr/0041-estorno-de-consumo.md) | Estorno de consumo: a alocação é removida e o fato fica na trilha | Aceito |
| [0042](adr/0042-codigo-automatico-da-ordem.md) | Código da ordem gerado pela sigla do tipo e por um contador por sigla | Aceito |
| [0043](adr/0043-centro-de-trabalho-ligado-pelo-nome.md) | Centro de trabalho cadastrado e ligado à ordem pelo nome | Aceito |
| [0044](adr/0044-vencimento-do-lote-calculado-na-consulta.md) | Vencimento do lote calculado na consulta | Aceito |
| [0045](adr/0045-correcao-de-contrato-errado.md) | Corrigir o contrato errado sem criar uma `/v2` | Aceito |
| [0046](adr/0046-sessao-unica-por-usuario.md) | Sessão única por usuário | Aceito |
| [0047](adr/0047-spring-boot-4-2-e-o-campo-instance.md) | Spring Boot 4.2 e o campo `instance` dos erros | Aceito |
| [0048](adr/0048-pdf-gerado-no-navegador.md) | PDF gerado no navegador, com jsPDF e fonte incorporada | Aceito |
| [0049](adr/0049-leitura-do-qr-pela-camera.md) | Leitura do QR da etiqueta pela câmera, com @zxing/library | Aceito |
| [0050](adr/0050-fornecedor-ligado-pelo-nome.md) | Fornecedor cadastrado e ligado à nota e ao lote pelo nome | Aceito |
| [0051](adr/0051-java-25.md) | Java 25 no backend, com a mesma versão no CI e nas imagens | Aceito |
| [0052](adr/0052-formatador-automatico.md) | Formatador automático: Palantir no backend e Prettier no frontend | Aceito |
