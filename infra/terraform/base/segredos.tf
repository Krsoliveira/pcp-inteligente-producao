# Só o cofre: o valor é gravado pelo dono do projeto com o gcloud (README) e nunca passa pelo estado do Terraform.
resource "google_secret_manager_secret" "senha_do_administrador" {
  secret_id = "pcp-senha-do-administrador"

  replication {
    auto {}
  }

  depends_on = [google_project_service.api]
}
