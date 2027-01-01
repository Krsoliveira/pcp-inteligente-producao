#!/usr/bin/env bash
# O Java do pom.xml, das duas imagens do backend e do CI tem de ser o mesmo (ADR-0051). O Dependabot atualiza só a
# imagem: sem isto, o CI testaria com um Java e a produção rodaria com outro.
# Uso, na raiz do repositório: conferir-versao-do-java.sh <versão do CI>
set -euo pipefail

ci=$1
pom=$(sed -nE 's#.*<java\.version>([0-9]+)</java\.version>.*#\1#p' backend/pom.xml)
build=$(sed -nE 's/^FROM maven:.*-temurin-([0-9]+).*/\1/p' backend/Dockerfile)
execucao=$(sed -nE 's/^FROM eclipse-temurin:([0-9]+).*/\1/p' backend/Dockerfile)

for versao in "$pom" "$build" "$execucao"; do
  if [ "$versao" != "$ci" ]; then
    echo "::error::Java diferente: CI '$ci', pom.xml '$pom', imagem de build '$build', imagem final '$execucao'. Atualize os quatro juntos (ADR-0051)."
    exit 1
  fi
done
echo "Java $ci no CI, no pom.xml e nas duas imagens."
