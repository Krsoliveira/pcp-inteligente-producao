locals {
  imagens = "${var.regiao}-docker.pkg.dev/${var.projeto}/pcp"

  # No Windows, o Git pode entregar os arquivos com CRLF, que quebra o script no Linux.
  arquivos = {
    for nome in ["iniciar.sh", "docker-compose.yml", "Caddyfile"] :
    nome => replace(file("${path.module}/arquivos/${nome}"), "\r\n", "\n")
  }

  metadados_da_aplicacao = {
    startup-script               = local.arquivos["iniciar.sh"]
    pcp-compose                  = local.arquivos["docker-compose.yml"]
    pcp-caddyfile                = local.arquivos["Caddyfile"]
    pcp-imagens                  = local.imagens
    pcp-versao                   = var.versao
    pcp-segredo-do-administrador = data.google_secret_manager_secret.senha_do_administrador.name
  }
}

data "google_compute_zones" "disponiveis" {
  region = var.regiao
}

# O script só roda no boot: sem recriar, uma versão nova ficaria nos metadados e não subiria.
resource "terraform_data" "aplicacao" {
  input = local.metadados_da_aplicacao
}

# Exceção aceita no ADR-0039: a demonstração é um site público e o firewall só abre 80 e 443. Balanceador ou Cloud NAT
# custariam mais do que a própria instância.
#trivy:ignore:GCP-0031
resource "google_compute_instance" "demonstracao" {
  name         = "pcp-demonstracao"
  machine_type = var.tipo_da_instancia
  zone         = data.google_compute_zones.disponiveis.names[0]
  tags         = [local.etiqueta_da_instancia]

  boot_disk {
    initialize_params {
      image = "debian-cloud/debian-13"
      size  = 30
      type  = "pd-standard"
    }
  }

  network_interface {
    subnetwork = google_compute_subnetwork.demonstracao.id

    # IP temporário: some com a instância.
    access_config {}
  }

  service_account {
    email = google_service_account.instancia.email
    # O escopo é o teto; quem limita o acesso são os papéis da conta (iam.tf).
    scopes = ["cloud-platform"]
  }

  shielded_instance_config {
    enable_secure_boot = true
  }

  metadata = merge(local.metadados_da_aplicacao, {
    enable-oslogin         = "TRUE"
    block-project-ssh-keys = "TRUE"
  })

  lifecycle {
    replace_triggered_by = [terraform_data.aplicacao]
  }

  # O primeiro boot já precisa ler o segredo e baixar as imagens.
  depends_on = [
    google_artifact_registry_repository_iam_member.instancia_le_imagens,
    google_secret_manager_secret_iam_member.instancia_le_a_senha,
  ]
}
