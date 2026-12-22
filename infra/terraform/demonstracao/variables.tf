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
