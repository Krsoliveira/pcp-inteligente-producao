output "endereco_das_imagens" {
  description = "Prefixo das imagens no Artifact Registry."
  value       = "${var.regiao}-docker.pkg.dev/${var.projeto}/${google_artifact_registry_repository.imagens.repository_id}"
}

output "provedor_do_github" {
  description = "Provedor de identidade a informar na autenticação do GitHub Actions."
  value       = google_iam_workload_identity_pool_provider.github.name
}

output "conta_publicadora" {
  description = "Conta de serviço que o GitHub Actions assume."
  value       = google_service_account.publicador.email
}
