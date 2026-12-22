#!/usr/bin/env bash
# Constrói a imagem do backend reaproveitando um ~/.m2 já baixado, para não depender do Maven Central (429).
# Uso: construir-imagem-backend.sh <tag> <pasta-m2> [opções do docker build]
set -euo pipefail

tag=$1
pasta_m2=$2
shift 2

base_maven=$(sed -n 's/^FROM \(maven:[^ ]*\) AS build$/\1/p' backend/Dockerfile)
if [ -z "$base_maven" ]; then
  echo "Não achei a imagem do Maven em backend/Dockerfile." >&2
  exit 1
fi
mkdir -p "$pasta_m2/repository"

docker build -t pcp-maven-com-cache -f - "$pasta_m2" <<DOCKERFILE
FROM $base_maven
COPY repository /root/.m2/repository
DOCKERFILE

docker build -t "$tag" --build-context "$base_maven=docker-image://pcp-maven-com-cache" "$@" backend
