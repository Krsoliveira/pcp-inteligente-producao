# Quebras de contrato aceitas

Lida pelo oasdiff (`--err-ignore`) no workflow Higiene do PR. Cada linha com método e rota aceita **uma** mudança, com o
texto exato que o oasdiff imprime; todo o resto continua reprovando. Só entra aqui a quebra decidida em ADR
ou, pelo ADR-0045, a correção de documentação errada que um teste comprove. Depois do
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

## ADR-0045: a documentação mostrava os campos de outro tipo

A API sempre exigiu e devolveu estes campos; só o contrato estava errado, porque dois tipos dividiam o mesmo nome.

- POST /api/v1/notas-fiscais added the new required request property `itens/items/dataFabricacao`
- POST /api/v1/notas-fiscais added the new required request property `itens/items/dataValidade`
- POST /api/v1/notas-fiscais added the new required request property `itens/items/numeroLote`
- POST /api/v1/notas-fiscais added the new required request property `itens/items/quantidade`
- GET /api/v1/relatorios/consumo-de-ordens removed the optional property `linhas/items/alocacoes` from the response with the `200` status
- GET /api/v1/relatorios/consumo-de-ordens removed the optional property `linhas/items/justificativa` from the response with the `200` status
- GET /api/v1/relatorios/consumo-de-ordens the response property `linhas/items/quantidadeConsumida` became optional for the status `200`
- GET /api/v1/relatorios/consumo-de-ordens the `linhas/items/quantidadeConsumida` response property's min was unset from `0.00` for the response status `200`
- GET /api/v1/relatorios/consumo-de-ordens removed the required property `linhas/items/consumoId` from the response with the `200` status
