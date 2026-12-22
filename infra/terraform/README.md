# Terraform da demonstração no GCP

Ambiente temporário para demonstrar o PCP no Google Cloud. A decisão, a ficha da instância e os custos estão no
[ADR-0039](../../docs/adr/0039-demonstracao-no-gcp-com-terraform.md).

| Pasta | O que tem | Ciclo de vida |
|---|---|---|
| `base/` | APIs, Artifact Registry, autenticação do GitHub Actions, alerta de orçamento | Permanente |
| `demonstracao/` | Rede, firewall e conta de serviço da instância | Criada e destruída a cada demonstração |

A instância e a publicação da aplicação ainda não existem: são a terceira entrega do ADR.

## Antes do primeiro `apply`

1. Projeto no GCP com faturamento ativo e `gcloud auth application-default login`.
2. Conferir os custos marcados como não verificados no ADR-0039.
3. Criar, uma única vez, o bucket do estado. Ele fica fora do Terraform porque precisa existir antes dele:

```bash
gcloud storage buckets create gs://<bucket> --project=<projeto> --location=us-central1 \
  --uniform-bucket-level-access --public-access-prevention
gcloud storage buckets update gs://<bucket> --versioning
```

## Uso

O `apply` e o `destroy` são manuais, do dono do projeto. Em cada pasta, `base/` primeiro:

```bash
terraform init -backend-config="bucket=<bucket>"
terraform plan -out=plano.tfplan     # pede as variáveis; leia antes de aplicar
terraform apply plano.tfplan
```

Ao terminar a demonstração, `terraform destroy` **só em `demonstracao/`**. Os valores das variáveis podem ficar num
`terraform.tfvars` local, que o Git ignora.

## Conferir sem conta no GCP

O mesmo que o CI roda, em cada pasta:

```bash
terraform fmt -check
terraform init -backend=false
terraform validate
terraform test
```

O CI também varre a configuração com o Trivy. Ele **não acusa firewall aberto em regra com `target_tags`**, que é o caso
daqui: quem barra isso são os testes de `demonstracao/`. Regra de firewall nova precisa de teste.
