# Demonstração no GCP com Terraform: evidências

Em 2026-12-22 a aplicação completa foi criada no Google Cloud pelo Terraform deste repositório. O ambiente é temporário:
sobe para ser mostrado e é destruído depois, então o endereço das telas não fica no ar. O código está em
[`infra/terraform`](../infra/terraform/README.md) e a decisão, no [ADR-0039](adr/0039-demonstracao-no-gcp-com-terraform.md).

## A aplicação no ar

O endereço na barra é o da instância: `35-226-73-124.sslip.io` aponta para o IP dela. Os dados são sintéticos.

![Dashboard do PCP aberto no endereço da instância do GCP](imagens/gcp-dashboard-2026-12.png)

![Tela de login do PCP aberta no endereço da instância do GCP](imagens/gcp-login-2026-12.png)

## O que o Terraform criou

| Parte | Recursos | Conteúdo |
|---|---|---|
| `base/` (permanente) | 16 | 8 APIs, registro de imagens, identidade do GitHub Actions, cofre da senha, alerta de orçamento |
| `demonstracao/` (temporária) | 9 | Rede, firewall, conta de serviço, permissões e a instância `e2-micro` com Debian 13 |

Com o ambiente no ar, um `terraform plan` nas duas partes não encontrou diferença entre o código e a nuvem:

```text
No changes. Your infrastructure matches the configuration.
```

Recursos da `demonstracao/` (`terraform state list`, sem as fontes de dados):

```text
google_artifact_registry_repository_iam_member.instancia_le_imagens
google_compute_firewall.ssh_pelo_iap
google_compute_firewall.web
google_compute_instance.demonstracao
google_compute_network.demonstracao
google_compute_subnetwork.demonstracao
google_secret_manager_secret_iam_member.instancia_le_a_senha
google_service_account.instancia
terraform_data.aplicacao
```

## Publicação das imagens

A [execução do workflow](https://github.com/Krsoliveira/pcp-inteligente-producao/actions/runs/51200107650) construiu as
imagens do commit `df679be`, reprovaria vulnerabilidade alta ou crítica com correção e as publicou no Artifact Registry.
O GitHub Actions se autentica com uma credencial temporária: não há chave do GCP guardada no repositório.

## Verificações feitas de fora

| Verificação | Resultado |
|---|---|
| HTTPS | Certificado válido, com HSTS e CSP |
| HTTP | Redireciona para HTTPS (308) |
| API sem token | 401 |
| Portas 22, 5432 e 8080 | Fechadas |
| Do `apply` até a API responder | Cerca de 10 minutos |
| Login | 18 s na primeira tentativa; de 2 a 4 s nas seguintes |

A lentidão vem da `e2-micro`, que tem 1 GB de memória e CPU compartilhada. Foi uma escolha: o objetivo é demonstrar a
infraestrutura com custo perto de zero, não desempenho.
