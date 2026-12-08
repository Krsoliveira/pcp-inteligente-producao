#!/usr/bin/env bash
# Gera a SBOM (CycloneDX JSON) com o Trivy e reprova se ela vier vazia.
# Uso: gerar-sbom.sh image <imagem> <saida>   — o que vai para o Railway (sistema, JRE/Nginx, jar)
#      gerar-sbom.sh fs <pasta> <saida>        — dependências pelo lockfile (o bundle minificado não as revela)
# O CI e o release.yml chamam este mesmo script, para a SBOM da release ser a que o PR já validou.
set -euo pipefail

if [ "$#" -ne 3 ]; then
  echo "uso: $0 image|fs <alvo> <saida>" >&2
  exit 2
fi
tipo="$1"
alvo="$2"
saida="$3"

case "$tipo" in
  image|fs) ;;
  *) echo "tipo inválido: $tipo (use image ou fs)" >&2; exit 2 ;;
esac

trivy "$tipo" --quiet --format cyclonedx --output "$saida" "$alvo"

componentes=$(jq '.components | length' "$saida")
if [ "$componentes" -eq 0 ]; then
  echo "::error::SBOM vazia para $alvo"
  exit 1
fi
echo "SBOM de $alvo: $componentes componentes em $saida"
