terraform {
  required_version = "~> 1.17.0"

  required_providers {
    google = {
      source  = "hashicorp/google"
      version = "~> 8.12"
    }
  }

  # O nome do bucket vem no init (-backend-config), porque é único no mundo e não é do código.
  backend "gcs" {
    prefix = "demonstracao"
  }
}
