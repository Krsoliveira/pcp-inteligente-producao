# ADR-0052: formatador automático no backend e no frontend

- **Status**: Aceito
- **Data**: 2026-12-24
- **Issue**: #289
- **Substitui**: a decisão de não ter formatador, no [ADR-0032](0032-oxlint-no-frontend.md)

## Contexto

O Checkstyle e o Oxlint barram defeito e código suspeito, mas não padronizam a aparência do código. O estilo dependia de
quem escrevia. O ADR-0032 deixou o formatador de fora para não misturar o histórico. O Git resolve essa objeção: o
`git blame` ignora os commits listados em `.git-blame-ignore-revs`.

## Decisão

- **Backend**: Palantir Java Format, pelo plugin do Spotless.
- **Frontend**: Prettier, com 120 colunas, aspas simples e sem ponto e vírgula, como o código já era escrito.
- As versões são fixas: versão nova do formatador pode mudar o código todo e vai em PR próprio.
- O CI e o hook de pre-commit reprovam arquivo fora do formato. A checagem cobre o código todo, não só o que mudou.
- Commit de formatação em massa não leva outra mudança e entra em `.git-blame-ignore-revs`.

## Alternativas consideradas

Medição em 2026-12-24, sobre a `develop`:

| Alternativa | Arquivos | Linhas (+ e −) | Por que foi descartada |
|---|---|---|---|
| Google Java Format (AOSP) | 443 de 465 | 30.656 | Limite de 100 colunas; muda cerca de 70% mais linhas que o Palantir (17.929) |
| Prettier com 100 colunas | 203 de 240 | 14.392 | Muda cerca de 45% mais linhas que com 120 (9.883) |
| Conferir só os arquivos alterados (*ratchet*) | — | — | No Windows, o fim de linha faz arquivo intacto parecer alterado, e o hook barra commit de merge |
| Continuar sem formatador | — | — | O custo de adotar cresce junto com o código |

## Consequências

- A revisão deixa de tratar de estilo.
- O código compilado do backend ficou idêntico, byte a byte, nas 588 classes. No frontend, 2 dos 91 arquivos gerados
  mudaram só na forma de escrever um espaço.
- A checagem soma cerca de 8 segundos ao build do backend e 5 ao do frontend.
- Branches abertas antes da formatação conflitam: é preciso formatá-las antes de atualizar com a `develop`.
- O formatador do Java baixa do Maven Central na primeira execução. O build da imagem e o CodeQL pulam a checagem, que já
  roda no job do backend: sem isso, uma resposta 429 do Maven Central impedia gerar a imagem.
