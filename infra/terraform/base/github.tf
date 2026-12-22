# O GitHub Actions troca o token da própria execução por uma credencial temporária: não existe chave para vazar.
resource "google_iam_workload_identity_pool" "github" {
  workload_identity_pool_id = "github"
  display_name              = "GitHub Actions"

  depends_on = [google_project_service.api]
}

resource "google_iam_workload_identity_pool_provider" "github" {
  workload_identity_pool_id          = google_iam_workload_identity_pool.github.workload_identity_pool_id
  workload_identity_pool_provider_id = "pcp-github"
  display_name                       = "Repositório do PCP"

  attribute_mapping = {
    "google.subject"          = "assertion.sub"
    "attribute.repository_id" = "assertion.repository_id"
  }

  # Só a develop deste repositório: PR, fork e outra branch ficam de fora.
  attribute_condition = "assertion.repository_id == '${var.repositorio_github_id}' && assertion.ref == 'refs/heads/develop'"

  oidc {
    issuer_uri = "https://token.actions.githubusercontent.com"
  }
}

resource "google_service_account" "publicador" {
  account_id   = "pcp-publicador"
  display_name = "Publica as imagens do PCP pelo GitHub Actions"

  depends_on = [google_project_service.api]
}

resource "google_service_account_iam_member" "github_assume_publicador" {
  service_account_id = google_service_account.publicador.name
  role               = "roles/iam.workloadIdentityUser"
  member             = "principalSet://iam.googleapis.com/${google_iam_workload_identity_pool.github.name}/attribute.repository_id/${var.repositorio_github_id}"
}

resource "google_artifact_registry_repository_iam_member" "publicador_escreve" {
  location   = google_artifact_registry_repository.imagens.location
  repository = google_artifact_registry_repository.imagens.name
  role       = "roles/artifactregistry.writer"
  member     = google_service_account.publicador.member
}
