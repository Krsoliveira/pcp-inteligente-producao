#!/usr/bin/env bash
# Baixa a SBOM a varrer: a da última release ou, enquanto não há release, a do último CI verde da develop.
# Falha se não achar nenhuma: varredura sem alvo não pode terminar verde.
# Uso: baixar-sbom.sh <backend-imagem|frontend-imagem|frontend-dependencias>   (precisa de REPO e GH_TOKEN)
set -euo pipefail

sbom=$1
arquivo="sbom-${sbom}.cdx.json"

tag=$(gh release list --repo "$REPO" --exclude-drafts --exclude-pre-releases --json tagName,isLatest \
  -q '.[] | select(.isLatest) | .tagName')
if [ -n "$tag" ]; then
  gh release download "$tag" --repo "$REPO" --pattern "$arquivo"
  origem="release $tag"
else
  # Só execuções de push: a de um PR de fork também pode vir de uma branch chamada develop.
  execucao=$(gh run list --repo "$REPO" --workflow ci.yml --branch develop --event push --status success \
    --limit 1 --json databaseId -q '.[].databaseId')
  if [ -z "$execucao" ]; then
    echo "::error::Não há release nem CI verde da develop com SBOM para varrer."
    exit 1
  fi
  # O artefato leva o nome da imagem: sbom-backend ou sbom-frontend.
  if ! gh run download "$execucao" --repo "$REPO" --name "sbom-${sbom%%-*}"; then
    echo "::error::O CI $execucao da develop não tem a SBOM (artefato ausente ou expirado)."
    exit 1
  fi
  origem="develop, execução $execucao"
fi

if [ ! -s "$arquivo" ]; then
  echo "::error::$arquivo não veio de: $origem."
  exit 1
fi
echo "Varrendo $arquivo ($origem)"
