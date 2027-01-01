provider "google" {
  project = var.projeto
  region  = var.regiao

  # A API de orçamento exige um projeto de cota quando a credencial é a do usuário.
  user_project_override = true
  billing_project       = var.projeto
}
