# ADR-0047: Spring Boot 4.2 e o campo `instance` dos erros

- **Status**: Aceito
- **Data**: 2026-12-24
- **Complementa**: [ADR-0030](0030-migracao-spring-boot-3-para-4.md) (migração para o Spring Boot 4) e [ADR-0014](0014-protecao-da-borda-http.md) (proteção da borda)
- **Issue**: #216

## Contexto

O Spring Boot 4.2 traz o Spring Framework 7.1, que deixou de preencher sozinho o `instance` do `ProblemDetail`. Sem
ajuste, toda resposta de erro perderia o campo, que faz parte do contrato de `/api/v1`. É o mesmo tipo de mudança que
aconteceu com o `type` no Spring 7.0 (ADR-0030).

## Decisão

- Atualizar para o Spring Boot 4.2.1.
- Um `ErrorResponse.Interceptor`, registrado em `ConfiguracaoDosErros`, preenche o `instance` com o caminho da
  requisição. É o ponto por onde passa todo `ProblemDetail` devolvido pela API, e é o caminho que o Spring indica.
- `server.forward-headers-strategy: native` ficou obsoleto e vira `server.request.header.forwarded.strategy: web-server`,
  com o mesmo efeito. Os dois juntos impedem a aplicação de subir.

## Alternativas consideradas

| Alternativa | Por que foi descartada |
|---|---|
| Ficar no 4.1 | Funciona hoje, mas só adia a mudança |
| Aceitar o erro sem `instance` | Remove campo do contrato, o que exigiria uma `/v2` |
| Preencher no `beforeBodyWrite`, onde está o `type` | Não alcança os erros devolvidos em `ResponseEntity`: 7 dos 9 testes de formato continuavam falhando |

## Consequências

- **Positivas**: o corpo dos erros continua igual, e o `FormatoDosErrosApiTest` passa sem mudança.
- **Dívida**: o `TestRestTemplate`, usado nos testes de integração, ficou obsoleto no 4.2. Ainda funciona; o substituto é
  o `RestTestClient`.
- **Rollback**: reverter o PR. Não há migração de banco.
