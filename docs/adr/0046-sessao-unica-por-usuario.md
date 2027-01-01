# ADR-0046: Sessão única por usuário

- **Status**: Aceito
- **Data**: 2026-12-24
- **Complementa**: [ADR-0005](0005-autenticacao-jwt.md) (JWT) e [ADR-0035](0035-logs-de-seguranca-e-desempenho.md) (logs de segurança)
- **Issue**: #223
- **Spec**: [Sessão única por usuário](../specs/2026-12-sessao-unica.md), com as regras e os critérios de aceite

## Contexto

O token vale 8 horas, e nada impedia vários ao mesmo tempo para a mesma conta. Uma conta emprestada ou um computador
esquecido aberto continuavam funcionando sem ninguém perceber.

## Decisão

- Cada login gera um identificador de sessão aleatório. Ele vai no token (`sid`) e na coluna `usuario.sessao_atual` (V27).
- A cada requisição, o `sid` do token tem de ser igual ao da coluna. O usuário já era lido do banco a cada requisição,
  então não há consulta nova. Os dois ausentes contam como iguais: o token emitido antes da V27 vale até o próximo login.
- O login mais recente vence. A sessão anterior recebe 401 com `codigo: SESSAO_SUBSTITUIDA` em rota protegida.
- O código só aparece para um token que seria aceito se a sessão fosse a atual. Os demais 401 continuam sem corpo.
- A sessão é gravada por um `UPDATE` só dessa coluna, e a gravação geral do usuário não a altera. Sem isso, uma troca de
  perfil simultânea ao login regravaria a linha inteira e restauraria a sessão antiga.
- A recusa gera o evento `sessao_substituida` em `pcp.seguranca`, com o e-mail mascarado e sem token nem sessão.

## Alternativas consideradas

| Alternativa | Por que foi descartada |
|---|---|
| Recusar o login novo enquanto houver sessão ativa | Quem fecha o navegador sem sair ficaria preso por até 8 horas |
| Tabela de sessões, com lista e encerramento remoto | Resolve mais do que foi pedido; a coluna não impede criá-la depois |
| Comparar só o horário de emissão do token | Tem precisão de segundos: dois logins no mesmo segundo valeriam juntos |

## Consequências

- **Positivas**: uma conta usada por outra pessoa fica visível, porque o dono perde a sessão e é avisado.
- **Negativas**: duas pessoas na mesma conta se derrubam. Cada integração precisa da própria conta. A tela só descobre na
  próxima requisição.
- **Limite**: sair ainda não invalida o token no servidor; ele só é apagado do navegador.
- **Rollback**: voltar o código. A versão anterior ignora a coluna e o `sid`, e os tokens continuam válidos.
