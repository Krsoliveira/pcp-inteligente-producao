#!/usr/bin/env bash
# Testa o Nginx da imagem do frontend contra uma API de mentira: saúde pública e número de processos (#234).
# Uso: testar-imagem-frontend.sh <imagem>
set -euo pipefail

imagem=$1
readonly VALIDADE_DO_CACHE=5
readonly PROCESSOS=2
rede="teste-frontend-$$"
api="$rede-api"
frontend="$rede-nginx"
falhas=0

limpar() {
  docker rm -f "$api" "$frontend" > /dev/null 2>&1 || true
  docker network rm "$rede" > /dev/null 2>&1 || true
}
trap limpar EXIT

conferir() { # <descrição> <esperado> <obtido>
  if [ "$2" = "$3" ]; then
    echo "ok: $1"
  else
    echo "::error::$1: esperado '$2', obtido '$3'" >&2
    falhas=$((falhas + 1))
  fi
}

codigo() { curl -s -m 15 -o /dev/null -w '%{http_code}' "$@" || true; }
consultas_na_api() { docker logs "$api" 2>&1 | grep -c 'GET /actuator' || true; }
esperar_o_cache_vencer() { sleep $((VALIDADE_DO_CACHE + 1)); }

# A própria imagem faz o papel da API. O arquivo /tmp/sem-banco simula o banco fora do ar.
CONFIGURACAO_DA_API='server {
  listen 8080;
  add_header Vary Origin always;
  add_header Cache-Control no-store always;
  default_type application/json;
  location / {
    if (-f /tmp/sem-banco) { return 503 "{\"status\":\"DOWN\"}"; }
    return 200 "{\"status\":\"UP\"}";
  }
}'
export CONFIGURACAO_DA_API

docker network create "$rede" > /dev/null
docker run -d --name "$api" --network "$rede" --network-alias api -e CONFIGURACAO_DA_API --entrypoint sh "$imagem" \
  -c 'echo "$CONFIGURACAO_DA_API" > /etc/nginx/conf.d/default.conf && exec nginx -g "daemon off;"' > /dev/null
docker run -d --name "$frontend" --network "$rede" -e BACKEND_ENDERECO=api:8080 -p 127.0.0.1::8080 "$imagem" > /dev/null
base="http://$(docker port "$frontend" 8080/tcp | head -n 1)"
curl -s --retry 20 --retry-delay 1 --retry-all-errors -o /dev/null "$base/saude"

conferir "processos do Nginx" "$PROCESSOS" "$(docker exec "$frontend" ps | grep -c '[w]orker process')"
conferir "API no ar: corpo" '{"status":"UP"}' "$(curl -s -m 15 "$base/actuator/health")"
conferir "API no ar: código" 200 "$(codigo "$base/actuator/health")"
conferir "só leitura" 403 "$(codigo -X POST "$base/actuator/health")"

esperar_o_cache_vencer
antes=$(consultas_na_api)
seq 30 | xargs -P 10 -I{} curl -s -m 15 -o /dev/null -H 'Origin: https://{}.test' "$base/actuator/health?{}"
novas=$(($(consultas_na_api) - antes))
conferir "30 consultas variadas em até 5 s chegam no máximo 2 vezes à API" sim "$([ "$novas" -ge 1 ] && [ "$novas" -le 2 ] && echo sim || echo "$novas")"

antes=$(consultas_na_api)
codigo "$base/actuator/env" > /dev/null
codigo "$base/actuator/health/db" > /dev/null
conferir "o resto do Actuator não chega à API" "$antes" "$(consultas_na_api)"

docker exec "$api" touch /tmp/sem-banco
esperar_o_cache_vencer
conferir "banco fora do ar" 503 "$(codigo "$base/actuator/health")"

docker stop "$api" > /dev/null
esperar_o_cache_vencer
# 502 ou 504, conforme o endereço da API já tenha saído da rede ou ainda não responda.
conferir "API fora do ar" sim "$(codigo "$base/actuator/health" | sed 's/^50[24]$/sim/')"
conferir "o health check do deploy não depende da API" 200 "$(codigo "$base/saude")"

if [ "$falhas" -gt 0 ]; then exit 1; fi
