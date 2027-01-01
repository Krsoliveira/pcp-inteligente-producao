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

variable "tipo_da_instancia" {
  description = "Tipo da instância. Só a e2-micro está no nível gratuito."
  type        = string
  default     = "e2-micro"
}

variable "versao" {
  description = "Commit publicado pelo workflow de imagens (SHA completo)."
  type        = string

  validation {
    condition     = can(regex("^[0-9a-f]{40}$", var.versao))
    error_message = "Use o SHA completo do commit, com 40 caracteres."
  }
}
