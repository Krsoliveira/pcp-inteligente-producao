mock_provider "google" {}

variables {
  projeto               = "projeto-de-teste"
  conta_de_faturamento  = "000000-000000-000000"
  repositorio_github_id = "123"
}

run "github_so_entra_pela_develop_deste_repositorio" {
  command = plan

  assert {
    condition     = google_iam_workload_identity_pool_provider.github.attribute_condition == "assertion.repository_id == '123' && assertion.ref == 'refs/heads/develop'"
    error_message = "A condição precisa limitar o repositório e a branch."
  }
}

run "recusa_orcamento_zerado" {
  command = plan

  variables {
    orcamento_mensal = 0
  }

  expect_failures = [var.orcamento_mensal]
}
