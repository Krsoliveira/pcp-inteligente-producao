mock_provider "google" {
  mock_data "google_compute_zones" {
    defaults = {
      names = ["us-central1-a"]
    }
  }

  mock_resource "google_service_account" {
    defaults = {
      email  = "pcp-demonstracao@projeto-de-teste.iam.gserviceaccount.com"
      member = "serviceAccount:pcp-demonstracao@projeto-de-teste.iam.gserviceaccount.com"
    }
  }

  mock_resource "google_compute_instance" {
    defaults = {
      network_interface = { access_config = { nat_ip = "203.0.113.10" } }
    }
  }
}

variables {
  projeto = "projeto-de-teste"
  versao  = "0123456789abcdef0123456789abcdef01234567"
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

run "recusa_versao_que_nao_e_um_commit" {
  command = plan

  variables {
    versao = "latest"
  }

  expect_failures = [var.versao]
}

run "instancia_no_nivel_gratuito_com_conta_propria" {
  command = apply

  assert {
    condition     = google_compute_instance.demonstracao.machine_type == "e2-micro" && google_compute_instance.demonstracao.boot_disk[0].initialize_params[0].type == "pd-standard" && google_compute_instance.demonstracao.boot_disk[0].initialize_params[0].size <= 30
    error_message = "O padrão precisa caber no nível gratuito: e2-micro com até 30 GB de disco padrão."
  }

  assert {
    condition     = google_compute_instance.demonstracao.service_account[0].email == google_service_account.instancia.email
    error_message = "A instância não pode usar a conta padrão do Compute Engine."
  }

  assert {
    condition     = !strcontains(google_compute_instance.demonstracao.metadata["startup-script"], "\r")
    error_message = "O script precisa chegar com LF: com CRLF ele não roda no Linux."
  }
}
