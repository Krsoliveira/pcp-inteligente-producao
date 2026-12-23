# Quebras de contrato aceitas

Lida pelo oasdiff (`--err-ignore`) no workflow Higiene do PR. Cada linha com método e rota aceita **uma** mudança, com o
texto exato que o oasdiff imprime; todo o resto continua reprovando. Só entra aqui a quebra decidida em ADR. Depois do
merge, a linha pode ser apagada: a base já terá o contrato novo.

## ADR-0041: ações da trilha e permissões viram listas extensíveis nas respostas

Os valores devolvidos não mudam; o contrato deixa de prometer que a lista é fechada.

- GET /api/v1/auditoria/eventos removed the enum constraint from the `itens/items/acao` response property for the response status `200`
- GET /api/v1/acessos/eu removed the enum constraint from the `permissoes/items` response property for the response status `200`
- GET /api/v1/acessos/perfis removed the enum constraint from the `items/permissoes/items` response property for the response status `200`
- POST /api/v1/acessos/perfis removed the enum constraint from the `permissoes/items` response property for the response status `200`
- GET /api/v1/acessos/perfis/{id} removed the enum constraint from the `permissoes/items` response property for the response status `200`
- PUT /api/v1/acessos/perfis/{id} removed the enum constraint from the `permissoes/items` response property for the response status `200`

## ADR-0043: a entidade do evento da trilha também vira lista extensível na resposta

- GET /api/v1/auditoria/eventos removed the enum constraint from the `itens/items/tipoEntidade` response property for the response status `200`
