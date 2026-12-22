data "google_project" "atual" {}

locals {
  avisos_do_orcamento = [0.5, 0.9, 1.0]
}

# Avisa por e-mail quem administra o faturamento. Não desliga nada.
resource "google_billing_budget" "mensal" {
  billing_account = var.conta_de_faturamento
  display_name    = "PCP: demonstração"

  budget_filter {
    projects = ["projects/${data.google_project.atual.number}"]
  }

  amount {
    specified_amount {
      units = tostring(var.orcamento_mensal)
    }
  }

  dynamic "threshold_rules" {
    for_each = local.avisos_do_orcamento

    content {
      threshold_percent = threshold_rules.value
    }
  }

  depends_on = [google_project_service.api]
}
