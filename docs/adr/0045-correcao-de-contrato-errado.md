# ADR-0045: Corrigir o contrato errado sem criar uma /v2

- **Status**: Aceito
- **Data**: 2026-12-23
- **Complementa**: [ADR-0038](0038-fluxo-de-git-e-ci.md), na verificação do contrato
- **Issue**: #311

## Contexto

O springdoc identifica cada schema só pelo nome simples da classe. Dois pares de tipos tinham o mesmo nome (`Linha` e
`Item`), e um tipo de cada par sumiu do contrato:

- `GET /api/v1/relatorios/consumo-de-ordens` aparecia com os campos do lançamento de consumo;
- `POST /api/v1/notas-fiscais` aparecia com os campos do item adicional de consumo.

A API sempre funcionou certo. Mas, ao corrigir o contrato, o oasdiff vê campos removidos e campos novos obrigatórios e
reprova o PR, como se a API tivesse quebrado.

## Decisão

- Cada tipo ganha um nome próprio na documentação, com `@Schema(name = ...)`. As classes não mudam de nome.
- `NomesDosSchemasTest` reprova se dois tipos da API voltarem a dividir um nome.
- A correção de documentação errada pode entrar em `docs/api/oasdiff-excecoes.md`, sem `/v2`, quando:
  1. o que a API recebe e devolve não muda;
  2. um teste compara o contrato com os campos do tipo real;
  3. cada mudança tem a própria linha, com o texto exato do oasdiff.

Mudança no que a API recebe ou devolve continua exigindo `/v2`, ou um ADR próprio.

## Alternativas consideradas

| Alternativa | Por que foi descartada |
|---|---|
| Criar uma `/v2` | A API não mudou; seria uma versão nova para corrigir um texto |
| Usar o nome completo da classe em todos os schemas (`springdoc.use-fqn`) | Renomearia os 65 schemas e exporia os pacotes do código |
| Renomear as classes | Mais código alterado para o mesmo resultado; o nome curto é claro dentro do tipo que o contém |

## Consequências

- **Positivas**: o contrato descreve o que a API faz, e o DAST passa a enviar a nota fiscal com os campos certos.
- **Negativas**: quem gera código a partir do contrato vê os nomes `Linha` e `Item` mudarem. O frontend do projeto não
  gera código a partir dele.
- **Rollback**: reverter o PR.
