resource "google_artifact_registry_repository" "imagens" {
  repository_id = "pcp"
  location      = var.regiao
  format        = "DOCKER"
  description   = "Imagens da demonstração do PCP"

  # Guarda só o necessário para uma demonstração e uma volta atrás: imagem velha ocupa espaço cobrado.
  cleanup_policies {
    id     = "manter-as-recentes"
    action = "KEEP"

    most_recent_versions {
      keep_count = 2
    }
  }

  cleanup_policies {
    id     = "apagar-as-antigas"
    action = "DELETE"

    condition {
      older_than = "7d"
    }
  }

  depends_on = [google_project_service.api]
}
