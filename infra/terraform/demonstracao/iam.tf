# Conta própria da instância: a padrão do Compute Engine costuma ter permissão de edição no projeto inteiro.
resource "google_service_account" "instancia" {
  account_id   = "pcp-demonstracao"
  display_name = "Instância de demonstração do PCP"
}

resource "google_artifact_registry_repository_iam_member" "instancia_le_imagens" {
  location   = var.regiao
  repository = "pcp"
  role       = "roles/artifactregistry.reader"
  member     = google_service_account.instancia.member
}

data "google_secret_manager_secret" "senha_do_administrador" {
  secret_id = "pcp-senha-do-administrador"
}

resource "google_secret_manager_secret_iam_member" "instancia_le_a_senha" {
  secret_id = data.google_secret_manager_secret.senha_do_administrador.secret_id
  role      = "roles/secretmanager.secretAccessor"
  member    = google_service_account.instancia.member
}
