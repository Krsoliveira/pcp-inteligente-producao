# ADR-0040: DAST com o ZAP em ambiente descartável no CI

- **Status**: Aceito
- **Data**: 2026-12-22

## Contexto

O CI analisa código, dependências, imagens e Terraform, mas nada testava a aplicação **rodando**: cabeçalho ausente ou
resposta que vaza detalhe interno passariam despercebidos. É o que um DAST (teste dinâmico de segurança) encontra.

## Decisão

Usar o ZAP, em duas camadas:

- **Passivo, em todo PR:** navega e analisa as respostas, sem enviar ataque. Reprova alerta **médio ou alto**.
- **Ativo, semanal e antes de cada release** (`dast-ativo.yml`): ataca as rotas da API. Reprova alerta **alto**.

As duas rodam em um **ambiente descartável dentro do CI**: as imagens de produção, com o perfil `prod`, dados sintéticos e
senha criada a cada execução. Nunca contra o staging ou a produção.

Como funciona (`.github/scripts/dast.sh passivo|ativo`):

- varre, com login de administrador, as rotas do contrato (`docs/api/openapi.json`), com identificadores reais; o passivo
  varre também o frontend;
- **reprova se não conseguiu entrar logado**: só com respostas 401, um resultado limpo não provaria nada;
- exceção só em `.github/dast/excecoes.json`, pelo alerta específico (`10055-6`, e não a regra `10055` inteira) e com motivo;
- a regra 10062 (cartão na resposta) confunde o fim de alguns UUIDs com número de cartão. Ela não tem exceção:
  `gancho_zap.py` lê a resposta e só considera falso o número cujas aparições estão **todas** dentro de um UUID. Uma
  ocorrência sem prova reprova (#313). A decisão usa a lista interna do ZAP, porque o relatório às vezes omite ocorrências
  desta regra. Os casos estão em `testar_filtro.py`, que roda antes da varredura do PR;
- no ativo, o **detalhe dos alertas não é público**: o log mostra só a contagem, não há artefato, e o resultado vai para o
  Code Scanning, visível a quem tem escrita no repositório;
- só no ativo, o limite de tentativas de login é aumentado, para o ataque medir o login e não o limitador;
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
- Os corpos das escritas usam valores de exemplo: parte delas é aceita, e as que dependem de estado (concluir uma ordem,
  por exemplo) costumam ser recusadas. O log mostra quantas foram aceitas.
- A versão do ZAP é fixada por digest no script, e o Dependabot não a atualiza: a troca é manual.
