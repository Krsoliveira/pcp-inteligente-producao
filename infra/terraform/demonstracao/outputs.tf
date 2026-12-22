locals {
  ip_publico = google_compute_instance.demonstracao.network_interface[0].access_config[0].nat_ip
}

output "endereco" {
  description = "Endereço da demonstração. Responde alguns minutos depois do apply."
  value       = "https://${replace(local.ip_publico, ".", "-")}.sslip.io"
}

output "ssh" {
  description = "Comando para entrar na instância pelo IAP."
  value       = "gcloud compute ssh ${google_compute_instance.demonstracao.name} --project=${var.projeto} --zone=${google_compute_instance.demonstracao.zone} --tunnel-through-iap"
}
