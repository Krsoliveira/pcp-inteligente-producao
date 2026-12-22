locals {
  etiqueta_da_instancia = "pcp-demonstracao"

  # Faixa fixa de onde saem as conexões do IAP, documentada pelo Google.
  faixa_do_iap = "35.235.240.0/20"
}

resource "google_compute_network" "demonstracao" {
  name                    = "pcp-demonstracao"
  auto_create_subnetworks = false
}

resource "google_compute_subnetwork" "demonstracao" {
  name                     = "pcp-demonstracao"
  network                  = google_compute_network.demonstracao.id
  region                   = var.regiao
  ip_cidr_range            = "10.10.0.0/28"
  private_ip_google_access = true
}

# A demonstração é um site público: qualquer origem, mas só nas portas da web. A 80 serve para emitir o certificado e
# redirecionar para HTTPS.
resource "google_compute_firewall" "web" {
  name          = "pcp-demonstracao-web"
  network       = google_compute_network.demonstracao.name
  source_ranges = ["0.0.0.0/0"]
  target_tags   = [local.etiqueta_da_instancia]

  allow {
    protocol = "tcp"
    ports    = ["80", "443"]
  }
}

# SSH só pelo IAP, que exige login do Google e permissão no projeto.
resource "google_compute_firewall" "ssh_pelo_iap" {
  name          = "pcp-demonstracao-ssh-iap"
  network       = google_compute_network.demonstracao.name
  source_ranges = [local.faixa_do_iap]
  target_tags   = [local.etiqueta_da_instancia]

  allow {
    protocol = "tcp"
    ports    = ["22"]
  }
}
