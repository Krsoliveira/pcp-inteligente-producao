# Política de segurança

## Como relatar uma vulnerabilidade

**Não abra issue, discussão nem PR público.** Use o
[relato privado do GitHub](https://github.com/Krsoliveira/pcp-inteligente-producao/security/advisories/new): só quem
mantém o projeto vê o conteúdo, e a conversa sobre a correção acontece ali mesmo.

Informe, se possível:

- o tipo da falha e a parte afetada (API, frontend, imagem Docker, CI ou Terraform);
- o commit em que você a encontrou;
- os passos para reproduzir, de preferência no ambiente local;
- o impacto: o que alguém conseguiria fazer com ela.

Não inclua senhas, tokens nem dados pessoais reais no relato.

## O que esperar

Este é um projeto de portfólio, mantido por uma pessoa: os relatos são tratados conforme a disponibilidade, sem prazo
garantido, e não há recompensa financeira. Quando a falha for confirmada, a correção entra na `develop` com um teste que a
reproduz, sempre que possível. Se você quiser, seu nome aparece no crédito do aviso publicado.

Pedimos que não divulgue os detalhes antes da correção.

## Versões com suporte

Só o código atual da `develop` recebe correção.

## Escopo dos testes

Teste na sua máquina: o [README](README.md#como-rodar) mostra como subir a aplicação com dados sintéticos.

Não faça, em nenhum ambiente publicado:

- varredura automatizada, força bruta ou negação de serviço;
- acesso, alteração ou exclusão de dados de outras pessoas;
- engenharia social.

Falhas em serviços de terceiros, como GitHub, Railway e Google Cloud, devem ser relatadas a eles.
