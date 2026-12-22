mock_provider "google" {}

variables {
  projeto = "projeto-de-teste"
}

# O Trivy não acusa firewall aberto quando a regra tem target_tags: estes dois testes são a barreira.
run "ssh_so_pelo_iap" {
  command = plan

  assert {
    condition     = google_compute_firewall.ssh_pelo_iap.source_ranges == toset(["35.235.240.0/20"])
    error_message = "SSH não pode aceitar outra origem."
  }
}

run "publico_so_nas_portas_da_web" {
  command = plan

  assert {
    condition     = one(google_compute_firewall.web.allow).ports == tolist(["80", "443"])
    error_message = "Só 80 e 443 podem ficar abertas para a internet."
  }
}

run "recusa_regiao_fora_do_nivel_gratuito" {
  command = plan

  variables {
    regiao = "southamerica-east1"
  }

  expect_failures = [var.regiao]
}
