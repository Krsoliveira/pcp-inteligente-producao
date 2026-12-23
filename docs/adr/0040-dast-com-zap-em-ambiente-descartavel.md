# ADR-0040: DAST com o ZAP em ambiente descartável no CI

- **Status**: Aceito
- **Data**: 2026-12-22

## Contexto

O CI analisa código, dependências, imagens e Terraform, mas nada testava a aplicação **rodando**: cabeçalho ausente ou
resposta que vaza detalhe interno passariam despercebidos. É o que um DAST (teste dinâmico de segurança) encontra.

## Decisão

Usar o ZAP, em duas camadas:

- **Passivo, em todo PR:** navega e analisa as respostas, sem enviar ataque. Reprova alerta **médio ou alto**.
- **Ativo, semanal e antes de cada release** (próxima entrega): envia ataques. Reprova alerta **alto**.

As duas rodam em um **ambiente descartável dentro do CI**: as imagens de produção, com o perfil `prod`, dados sintéticos e
senha criada a cada execução. Nunca contra o staging ou a produção.

Como o passivo funciona (`.github/scripts/dast.sh`):

- varre o frontend e, com login de administrador, as rotas do contrato (`docs/api/openapi.json`), com identificadores reais;
- **reprova se não conseguiu entrar logado**: só com respostas 401, um resultado limpo não provaria nada;
- exceção só em `.github/dast/excecoes.json`, pelo alerta específico (`10055-6`, e não a regra `10055` inteira) e com motivo;
- ficam fora a troca de senha e as ações sobre usuários, que derrubariam o login da varredura.

## Alternativas

| Alternativa | Por que não |
|---|---|
| Atacar o staging no Railway | Suja os dados, passa pela rede de terceiros, esbarra no limite de tentativas e exige senha guardada |
| Action oficial do ZAP | Usa por padrão a imagem `stable`, que muda sozinha, e reprova por qualquer alerta, sem separar por gravidade |
| Só o Semgrep e o CodeQL | Leem o código; não veem a resposta que sai do Nginx e do Spring juntos |

## Consequências

- Cada PR ganha um job que constrói as duas imagens e faz a varredura.
- A borda do Railway (HTTPS e domínio) não é testada.
- O ZAP não conhece as regras de perfil: quem pode ver o quê continua coberto pelos testes de integração.
- As rotas de escrita recebem corpos genéricos e quase sempre respondem 400; o passivo analisa essa resposta de erro.
- A versão do ZAP é fixada por digest no script, e o Dependabot não a atualiza: a troca é manual.
