#!/usr/bin/env bash
# Sobe a demonstração (ADR-0039). O Compute Engine roda este script como root a cada boot da instância, então cada passo
# pode ser repetido. Acompanhar: sudo journalctl -u google-startup-scripts -f
set -euo pipefail

METADADOS=http://metadata.google.internal/computeMetadata/v1
PASTA=/var/lib/pcp
SEGREDOS_LOCAIS=$PASTA/segredos.env
MEMORIA_DE_TROCA=/swapfile

metadado() {
  curl -fsS --retry 5 --retry-connrefused --max-time 10 -H 'Metadata-Flavor: Google' "$METADADOS/$1"
}

valor_json() {
  sed -n "s/.*\"$1\": *\"\([^\"]*\)\".*/\1/p"
}

# A e2-micro tem 1 GB: sem memória de troca, o Java e o PostgreSQL juntos derrubam a instância.
ativar_memoria_de_troca() {
  if grep -q "^$MEMORIA_DE_TROCA " /proc/swaps; then return; fi
  if [ ! -f "$MEMORIA_DE_TROCA" ]; then
    fallocate -l 2G "$MEMORIA_DE_TROCA"
    chmod 600 "$MEMORIA_DE_TROCA"
    mkswap "$MEMORIA_DE_TROCA" >/dev/null
  fi
  swapon "$MEMORIA_DE_TROCA"
}

instalar_docker() {
  if docker compose version >/dev/null 2>&1; then return; fi
  export DEBIAN_FRONTEND=noninteractive
  apt-get -o Acquire::Retries=5 -qq update
  apt-get -o DPkg::Lock::Timeout=300 -qq install --no-install-recommends docker.io docker-cli docker-compose iptables
}

# Senha do banco e chave do JWT nascem e morrem com a instância: não passam pelo Terraform nem pelo Secret Manager.
gerar_segredos_locais() {
  if [ -s "$SEGREDOS_LOCAIS" ]; then return; fi
  local temporario=$SEGREDOS_LOCAIS.novo
  (umask 077
   printf 'DB_PASSWORD=%s\nJWT_SECRET=%s\n' "$(openssl rand -hex 32)" "$(openssl rand -hex 32)" > "$temporario")
  mv "$temporario" "$SEGREDOS_LOCAIS"
}

token_da_instancia() {
  metadado instance/service-accounts/default/token | valor_json access_token
}

senha_do_administrador() {
  local segredo=$1
  printf 'Authorization: Bearer %s' "$(token_da_instancia)" |
    curl -fsS --retry 5 --max-time 20 -H @- \
      "https://secretmanager.googleapis.com/v1/$segredo/versions/latest:access" |
    valor_json data | base64 -d
}

main() {
  ativar_memoria_de_troca
  instalar_docker

  mkdir -p "$PASTA"
  metadado instance/attributes/pcp-compose > "$PASTA/docker-compose.yml"
  metadado instance/attributes/pcp-caddyfile > "$PASTA/Caddyfile"

  gerar_segredos_locais
  set -a
  # shellcheck source=/dev/null
  . "$SEGREDOS_LOCAIS"
  set +a

  local ip segredo
  ip=$(metadado instance/network-interfaces/0/access-configs/0/external-ip)
  segredo=$(metadado instance/attributes/pcp-segredo-do-administrador)
  IMAGENS=$(metadado instance/attributes/pcp-imagens)
  VERSAO=$(metadado instance/attributes/pcp-versao)
  # O IP muda a cada criação; o sslip.io resolve 1-2-3-4.sslip.io para 1.2.3.4 e permite emitir o certificado.
  DOMINIO=${ip//./-}.sslip.io
  ADMIN_SENHA=$(senha_do_administrador "$segredo")
  if [ -z "$ADMIN_SENHA" ]; then
    echo "Segredo $segredo sem valor: ver o README do Terraform." >&2
    exit 1
  fi
  export IMAGENS VERSAO DOMINIO ADMIN_SENHA

  token_da_instancia | docker login -u oauth2accesstoken --password-stdin "https://${IMAGENS%%/*}" >/dev/null
  docker compose --project-directory "$PASTA" up -d --remove-orphans
  echo "Demonstração em https://$DOMINIO (o backend leva alguns minutos para responder)."
}

main
