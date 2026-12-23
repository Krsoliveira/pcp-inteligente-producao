# Terraform da demonstração no GCP

Ambiente temporário para demonstrar o PCP no Google Cloud. A decisão, a ficha da instância e os custos estão no
[ADR-0039](../../docs/adr/0039-demonstracao-no-gcp-com-terraform.md).

| Pasta | O que tem | Ciclo de vida |
|---|---|---|
| `base/` | APIs, Artifact Registry, cofre da senha do administrador, autenticação do GitHub Actions, alerta de orçamento | Permanente |
| `demonstracao/` | Rede, firewall, conta de serviço e a instância com a aplicação | Criada e destruída a cada demonstração |

## Antes do primeiro `apply`

1. Projeto no GCP com faturamento ativo e `gcloud auth application-default login`.
2. Ligar a API que o Terraform usa para ler o projeto; sem ela, o primeiro `plan` falha com `SERVICE_DISABLED`:

   ```bash
   gcloud services enable cloudresourcemanager.googleapis.com --project=<projeto>
   ```

3. Conferir os custos marcados como não verificados no ADR-0039.
4. Criar, uma única vez, o bucket do estado. Ele fica fora do Terraform porque precisa existir antes dele:

```bash
gcloud storage buckets create gs://<bucket> --project=<projeto> --location=us-central1 \
  --uniform-bucket-level-access --public-access-prevention
gcloud storage buckets update gs://<bucket> --versioning
```

## Preparar a base (uma vez)

O `apply` e o `destroy` são manuais, do dono do projeto. Os valores das variáveis podem ficar num `terraform.tfvars`
local, que o Git ignora.

1. Em `base/`:

   ```bash
   terraform init -backend-config="bucket=<bucket>"
   terraform plan -out=plano.tfplan     # leia antes de aplicar
   terraform apply plano.tfplan
   ```

2. Gravar a senha do administrador, com 8 caracteres ou mais. Ela não passa pelo Terraform. No console do Google Cloud:
   *Secret Manager* → `pcp-senha-do-administrador` → *Nova versão*. Não deixe quebra de linha no fim.
3. No GitHub, em *Settings* → *Secrets and variables* → *Actions* → *Variables*, criar com as saídas do passo 1:

   | Variável | Saída |
   |---|---|
   | `GCP_ENDERECO_DAS_IMAGENS` | `endereco_das_imagens` |
   | `GCP_PROVEDOR_DO_GITHUB` | `provedor_do_github` |
   | `GCP_CONTA_PUBLICADORA` | `conta_publicadora` |

## Subir e destruir a demonstração

1. *Actions* → `Publicar imagens no GCP` → *Run workflow*, na `develop`. O resumo da execução mostra a versão.
2. Em `demonstracao/`:

   ```bash
   terraform init -backend-config="bucket=<bucket>"
   terraform plan -var="versao=<sha>" -out=plano.tfplan
   terraform apply plano.tfplan
   ```

3. Abrir o `endereco` da saída, com `admin@pcp.local` e a senha gravada. A subida leva cerca de 10 minutos na `e2-micro`:
   instala o Docker, baixa as imagens, emite o certificado e carrega os dados sintéticos. Enquanto o backend não sobe, a
   página abre e a API responde 502. O primeiro login também é lento (18 s na medição de 2026-12-22; depois, de 2 a 4 s):
   para apresentar, suba com folga e navegue um pouco antes.
4. Ao terminar, `terraform destroy` **só em `demonstracao/`**.

Mudar a versão ou os arquivos de `demonstracao/arquivos/` recria a instância e os dados.

**Se não responder:** entre com o comando da saída `ssh` e veja `sudo journalctl -u google-startup-scripts` e
`sudo docker ps -a`. Se faltar memória, use `-var="tipo_da_instancia=e2-small"`, que é cobrada. Se o certificado não sair,
veja `sudo docker logs pcp-caddy-1`: o nome `sslip.io` é compartilhado e pode esbarrar no limite do emissor.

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
