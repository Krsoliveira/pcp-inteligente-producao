# ADR-0039: Ambiente de demonstração no GCP com Terraform

- **Status**: Aceito
- **Data**: 2026-12-22

## Contexto

O projeto é de portfólio e não tem infraestrutura como código. Queremos demonstrar a aplicação no Google Cloud,
criada e destruída por Terraform, pagando o mínimo e de preferência nada. O Railway continua como staging
(ADR-0033 e ADR-0038); este ambiente não o substitui e não é produção.

## Decisão

Um ambiente de **demonstração sob demanda**: uma única instância do Compute Engine que roda a aplicação com Docker
Compose, criada quando for preciso mostrar e destruída em seguida.

### Ficha da instância

| Campo | Definição |
|---|---|
| Finalidade | Demonstrar a aplicação e a infraestrutura como código |
| Carga | Caddy (HTTPS), frontend (Nginx), backend (Java) e PostgreSQL |
| Disponibilidade | Só durante a demonstração |
| Dados | Carga sintética a cada subida; sem dado real e sem backup; o `destroy` apaga tudo |
| Exposição | Portas 80 e 443 públicas; SSH somente por IAP |
| Configuração | `e2-micro` (tipo em variável), `us-central1`, disco padrão de 30 GB, conta de serviço própria |
| Custo | Meta: zero, dentro do nível gratuito (ver abaixo) |

### Componentes

- Rede própria, firewall e conta de serviço com papéis mínimos.
- Imagens no Artifact Registry e segredos no Secret Manager; os valores dos segredos não passam pelo estado do
  Terraform.
- GitHub Actions autenticado por Workload Identity Federation, sem chave JSON.
- Estado remoto em um bucket com versionamento, e alerta de orçamento. Os dois ficam fora do `destroy` da
  demonstração.
- HTTPS com certificado automático em um nome baseado no IP (por exemplo, `sslip.io`), porque o IP muda a cada
  subida. O login nunca trafega em HTTP.
- O `apply` e o `destroy` são manuais, feitos pelo dono do projeto.

### Custo

Pelo [nível gratuito do Google Cloud](https://docs.cloud.google.com/free/docs/free-cloud-features), consultado em
2026-12-22: uma `e2-micro` por mês em `us-west1`, `us-central1` ou `us-east1`, 30 GB de disco padrão e 1 GB de saída
da América do Norte.

Pelas páginas de preço consultadas no mesmo dia:

- [IPv4 externo em uso](https://cloud.google.com/vpc/network-pricing): US$ 0,005 por hora, com uma hora gratuita por mês.
  As páginas não dizem que a `e2-micro` gratuita o isenta: conte com essa cobrança enquanto a instância existir.
- [Artifact Registry](https://cloud.google.com/artifact-registry/pricing): 0,5 GB gratuito por mês.
- [Secret Manager](https://cloud.google.com/secret-manager/pricing): 6 versões ativas gratuitas por mês.

**Não verificado:** a situação do faturamento da conta. O alerta de orçamento avisa, mas não bloqueia o gasto.

## Alternativas consideradas

| Alternativa | Por que foi descartada |
|---|---|
| Cloud Run com Cloud SQL | Não encontramos nível sempre gratuito para o Cloud SQL, e o backend Java parte do zero a cada ociosidade |
| Cloud Run com PostgreSQL de outro provedor | O banco sairia do GCP, e o objetivo é demonstrar a infraestrutura nele |
| GKE | Complexidade e custo sem proporção com uma demonstração |
| Máquina maior sempre ligada | Custo mensal sem necessidade |
| Substituir o staging do Railway | O ambiente é temporário e não recebe a `develop` continuamente |

## Consequências

- **Positivas**: infraestrutura reproduzível e revisável, custo perto de zero e nenhum ambiente ocioso para manter.
- **Negativas / riscos**:
  - 1 GB de memória pode não bastar para o Java com o PostgreSQL. Se não bastar, usa-se um tipo maior só durante a
    demonstração, com o custo estimado antes.
  - O nome baseado no IP depende de um serviço de terceiros.
  - A primeira subida precisa confirmar que a carga sintética funciona com o perfil de produção e que o rate limit
    identifica o cliente atrás do Caddy (ADR-0014).
- **Rollback**: `terraform destroy`. Nada muda no Railway nem no código da aplicação.

## Entrega

1. Este ADR.
2. Rede, IAM, estado remoto, alerta de orçamento e varredura de IaC no CI.
3. Instância e publicação da aplicação.
