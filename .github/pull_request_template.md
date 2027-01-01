## Issue

Closes #

## Problema

<!-- O que motivou a mudança, em 1-3 frases. -->

## O que mudou

<!-- Resumo do que foi alterado e por quê, quando não for óbvio. -->

## Como foi testado

<!--
Comandos e resultado:
- backend: cd backend && mvn -B verify (precisa do Docker ligado)
- frontend: cd frontend && npm run lint && npm test && npm run build && npm audit --audit-level=high
Para tela: conferido no navegador (largura e tema) e no staging.
-->

## Riscos e rollback

<!-- O que pode dar errado e como desfazer. Migração? Contrato? Autorização? Dado pessoal? Deploy? -->

## Checklist

- [ ] Self-review feito antes de abrir
- [ ] Até ~400 linhas alteradas (dividir se maior; acima de 800 o CI bloqueia, salvo a label `pr-grande-justificado` com a razão acima)
- [ ] Refatoração em PR separado da mudança de comportamento
- [ ] Build, lint e testes passando localmente, resultado acima
- [ ] Mudança de comportamento com teste; bug com teste que falhava antes
- [ ] Erro não óbvio corrigido: lição registrada em `ia-memory` (ou "não se aplica")
- [ ] Contrato `/api/v1` só cresceu (nada removido nem renomeado) e `docs/api/openapi.json` atualizado pelo `ContratoDaApiTest`
- [ ] Endpoint novo: permissão no catálogo `Permissao`, `@PreAuthorize` e teste de 401, 403 e 200
- [ ] Mutação nova passa pela `ExecucaoAuditada` (assinatura e trilha de auditoria)
- [ ] Migração nova (nunca editei uma já aplicada)
- [ ] `.env.example` e `docs/deploy.md` atualizados se entrou variável nova
- [ ] Spec, ADR e documentação atualizados no mesmo PR quando o comportamento mudou
- [ ] Sem número mágico, sem dado pessoal em log, sem TODO sem issue
- [ ] Nenhuma menção a ferramenta de IA no título, no corpo ou nos commits
