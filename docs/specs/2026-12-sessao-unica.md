# Spec: Sessão única por usuário

- **Status**: Implementada (2026-12-24)
- **Data**: 2026-12-23
- **Issue**: [#223](https://github.com/Krsoliveira/pcp-inteligente-producao/issues/223)
- **ADRs relacionados**: [0005](../adr/0005-autenticacao-jwt.md) (JWT), [0021](../adr/0021-troca-de-senha-no-primeiro-acesso.md) (senha derruba tokens), [0035](../adr/0035-logs-de-seguranca-e-desempenho.md) (logs de segurança); a decisão está no [ADR-0046](../adr/0046-sessao-unica-por-usuario.md)
- **Risco**: Alto (autenticação, migração de banco e resposta nova em todos os endpoints)

## Problema

Quem entra no sistema recebe um token que vale 8 horas, e nada impede vários tokens ao mesmo tempo. Uma conta emprestada ou um computador esquecido aberto continuam funcionando sem ninguém perceber, e a trilha de auditoria não distingue quem agiu. O usuário decidiu que cada conta mantém uma sessão ativa por vez, em todos os perfis, inclusive Administrador.

## Quem usa e o que pode fazer

Vale para toda conta. Não há permissão nova, nem exceção por perfil. (P1)

## Regras de negócio

- **RN-01** Cada login com sucesso abre uma sessão nova e encerra a anterior da mesma conta. O login mais recente vence, sem perguntar.
- **RN-02** Login recusado não encerra nenhuma sessão. Só quem sabe a senha derruba a sessão de alguém.
- **RN-03** A sessão encerrada é recusada na próxima requisição, com 401 e `codigo: SESSAO_SUBSTITUIDA`. Nada é gravado.
- **RN-04** O código só aparece para um token que seria aceito se a sessão fosse a atual. Token falso, vencido, anterior à troca de senha ou de conta desativada recebe o 401 de hoje, sem corpo.
- **RN-05** Um token emitido antes desta mudança vale até vencer ou até o próximo login da conta. (P2)
- **RN-06** Trocar o perfil, desativar e reativar o usuário não alteram qual é a sessão atual. A troca de senha segue o ADR-0021.
- **RN-07** Abas do mesmo navegador compartilham a sessão. Um 401 de um token antigo nunca apaga a sessão nova aberta em outra aba.
- **RN-08** Quem perde a sessão vai para a tela de login, que explica o motivo e orienta a trocar a senha se não reconhece o acesso.
- **RN-09** Quando uma sessão encerrada tenta acessar, o log de segurança registra o evento, com o e-mail mascarado e sem token nem identificador de sessão. (P3)

## Critérios de aceite

- **CA-01** (RN-01, RN-03) Dada uma sessão em A, quando a mesma conta entra em B, então a próxima requisição de A recebe 401 `SESSAO_SUBSTITUIDA` e a de B funciona.
- **CA-02** (RN-03) Dada uma sessão substituída, quando ela tenta gravar, então recebe 401 e o dado não muda.
- **CA-03** (RN-02) Dada uma sessão ativa, quando alguém erra a senha da conta ou é barrado pelo limite de tentativas, então a sessão continua funcionando.
- **CA-04** (RN-04) Dado um token de sessão antiga que também venceu, foi adulterado, é anterior à troca de senha ou é de conta desativada, então a resposta é 401 sem `codigo`.
- **CA-05** (RN-05) Dada uma conta que ainda não entrou depois da V27, quando usa um token sem sessão, então ele é aceito; depois de um login novo, recebe 401 `SESSAO_SUBSTITUIDA`.
- **CA-06** (RN-01) Dados dois logins simultâneos da mesma conta, então os dois respondem 200 e exatamente um dos tokens funciona.
- **CA-07** (RN-06) Dados um login e uma troca de perfil simultâneos, então a sessão nova continua valendo e o perfil novo é gravado.
- **CA-08** (RN-01) Dadas duas contas diferentes, quando uma entra, então a sessão da outra não é afetada.
- **CA-09** (RN-08) Dada a tela de A aberta, quando a sessão dela é substituída, então a próxima ação leva ao login com a explicação; um 401 comum leva ao login sem ela.
- **CA-10** (RN-07) Dadas duas abas, quando a segunda entra de novo, então a primeira passa a usar a sessão nova, e a segunda continua logada mesmo depois de recarregar.
- **CA-11** (RN-07) Dada a troca de senha pela tela, quando uma requisição anterior termina depois do login novo, então a pessoa continua logada.
- **CA-12** (RN-09) Dada uma recusa por sessão substituída, então há um evento no log de segurança sem e-mail completo, token ou identificador de sessão.

## Contrato e dados

- **Migração V27:** coluna `usuario.sessao_atual` (`UUID`, aceita nulo, sem valor inicial). A issue previa V25, número já usado.
- **Token:** novo dado `sid`, um identificador aleatório criado a cada login.
- **Regra de comparação:** o `sid` do token tem de ser igual a `sessao_atual`; os dois ausentes também conta como igual, o que atende a RN-05.
- **Resposta nova:** 401 em Problem Details com `codigo: SESSAO_SUBSTITUIDA`. O 401 dos demais casos não muda. Nenhum campo existente muda, e `POST /auth/login` continua devolvendo só o token.
- **Custo por requisição:** nenhum acesso novo ao banco. O usuário já é lido a cada requisição.
- **Custo por login:** uma gravação a mais. Se ela falhar, o login falha e nenhum token é entregue.
- **Gravação isolada:** a sessão é gravada por um `UPDATE` só dessa coluna, e ela fica fora da gravação geral do usuário. Hoje essa gravação regrava a linha inteira, e uma troca de perfil simultânea restauraria a sessão antiga (CA-07).
- **Frontend:** antes de deslogar num 401, compara o token recusado com o que está guardado no navegador. Se forem diferentes, adota o guardado e não apaga nada.

## Alternativas

| Alternativa | Por que não |
|---|---|
| Recusar o login novo enquanto houver sessão ativa | Quem fecha o navegador sem sair ficaria preso por até 8 horas |
| Tabela de sessões, com lista e encerramento remoto | Resolve mais do que foi pedido; a coluna não impede criá-la depois |
| Comparar só o horário de emissão do token | Tem precisão de segundos: dois logins no mesmo segundo valeriam juntos |

## Premissas

- A tela de A só descobre na próxima requisição; não há aviso instantâneo. Uma tela parada continua mostrando o que já carregou.
- O que foi digitado e não salvo em A se perde, como hoje quando o token vence.

## Fora de escopo

- Listar sessões, encerrar uma sessão à distância e avisar por e-mail.
- Invalidar o token no servidor ao clicar em Sair. Hoje ele só é apagado do navegador.
- Renovação automática de token e segundo fator.

## Perguntas em aberto

| # | Pergunta | Dono | Resposta (data) |
|---|---|---|---|
| P1 | Contas compartilhadas, de demonstração ou usadas por integração também ficam com uma sessão só? | Usuário | Sim, sem exceção: cada pessoa ou integração usa a própria conta (2026-12-23) |
| P2 | Os tokens emitidos antes da mudança continuam valendo até vencer (8 horas) ou até o próximo login? | Usuário | Sim, para ninguém ser deslogado na publicação (2026-12-23) |
| P3 | Basta registrar a recusa no log de segurança, sem evento na trilha de auditoria? | Usuário | Sim: a trilha registra mudança de dado, e login não entra nela (2026-12-23) |

## Riscos e rollback

- **Sessões se derrubando em alternância:** duas pessoas na mesma conta se deslogam mutuamente. É o efeito pedido, e o limite de tentativas de login continua valendo.
- **Quem descobriu a senha derruba o dono:** ele já teria acesso hoje; agora o dono percebe, e a tela orienta a trocar a senha.
- **Testes:** os de API que entram mais de uma vez com a mesma conta e reutilizam o token antigo precisam de ajuste, sem afrouxar o que verificam.
- **DAST:** o script reutiliza o token do último login e continua válido. Se a varredura entrar com a conta do administrador, perde a sessão; o script já reprova quando faltam respostas com login. Conferir na T2.
- **Rollback:** a versão anterior ignora a coluna e o `sid`, e os tokens continuam válidos. Basta voltar o código; a coluna pode ficar.
- **Backup** antes de aplicar em ambiente com dados reais.

## Tarefas

| # | Tarefa (um PR) | Critérios | Status | PR |
|---|---|---|---|---|
| T1 | Frontend: 401 de token antigo não apaga a sessão nova, e o login explica a substituição | CA-09, CA-10, CA-11 | Concluída | [#324](https://github.com/Krsoliveira/pcp-inteligente-producao/pull/324) |
| T2 | Backend: V27, `sid`, recusa, log de segurança, ADR-0046, contrato e execução do DAST | CA-01 a CA-08, CA-12 | Concluída | [#325](https://github.com/Krsoliveira/pcp-inteligente-producao/pull/325) |

O frontend vai primeiro: sem o código novo ele não muda nada para o usuário, e quando o backend entrar a explicação já existe.

## Rastreabilidade

Completada em cada PR.

| Critério | Teste |
|---|---|
| CA-01, CA-02, CA-04 a CA-08, RN-06 | `SessaoUnicaApiTest` |
| CA-03 | `SessaoUnicaApiTest`, `SessaoComLimiteDeLoginApiTest` |
| CA-09 | `client.test.ts`, `LoginPage.test.tsx` |
| CA-10 | `client.test.ts` |
| CA-11 | `client.test.ts` |
| CA-12 | `SessaoUnicaApiTest` |
