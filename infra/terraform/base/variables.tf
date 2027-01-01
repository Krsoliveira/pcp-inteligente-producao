variable "projeto" {
  description = "ID do projeto no GCP."
  type        = string
}

variable "regiao" {
  description = "Região da demonstração. O nível gratuito da e2-micro só vale nestas três."
  type        = string
  default     = "us-central1"

  validation {
    condition     = contains(["us-west1", "us-central1", "us-east1"], var.regiao)
    error_message = "Use us-west1, us-central1 ou us-east1: fora delas a instância é cobrada."
  }
}

variable "conta_de_faturamento" {
  description = "ID da conta de faturamento (formato 000000-000000-000000)."
  type        = string
}

variable "orcamento_mensal" {
  description = "Valor mensal, na moeda da conta de faturamento, que dispara os avisos. Não bloqueia o gasto."
  type        = number
  default     = 10

  validation {
    condition     = var.orcamento_mensal >= 1 && floor(var.orcamento_mensal) == var.orcamento_mensal
    error_message = "Use um valor inteiro a partir de 1."
  }
}

variable "repositorio_github_id" {
  description = "ID numérico do repositório no GitHub. O nome pode ser reaproveitado por outra pessoa; o ID, não."
  type        = string
  default     = "1320299588"
}
