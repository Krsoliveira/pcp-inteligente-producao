#!/usr/bin/env bash
# DAST passivo (ADR-0040): sobe as imagens de produção com dados sintéticos, passa o ZAP no frontend e na API (com login) e
# reprova alerta médio ou alto que não esteja em .github/dast/excecoes.json. Não envia ataque.
# Uso: dast.sh <pasta-dos-relatorios>   (precisa das imagens pcp-backend:ci e pcp-frontend:ci)
set -euo pipefail

if [ "$#" -ne 1 ]; then
  echo "uso: $0 <pasta-dos-relatorios>" >&2
  exit 2
fi
relatorios=$1

ZAP=ghcr.io/zaproxy/zaproxy:2.17.1@sha256:d0fa70b1d435b883ed66ab97f8b50a5406dc75e9fbaeef80a8884293c8f9437c
PASTA_DAST=.github/dast
ENDERECO_LOCAL=http://127.0.0.1:8089
ENDERECO_NA_REDE=http://frontend:8080
ADMIN=admin@pcp.local
RISCO_MEDIO=2
MINIMO_DE_RESPOSTAS_COM_LOGIN=25
SEGUNDOS_PARA_SUBIR=240
MINUTOS_POR_VARREDURA=5

JWT_SECRET=$(openssl rand -hex 32)
ADMIN_SENHA=$(openssl rand -hex 16)
export JWT_SECRET ADMIN_SENHA

compose() {
  docker compose -f docker-compose.prod.yml -f "$PASTA_DAST/docker-compose.yml" "$@"
}

encerrar() {
  compose down --volumes --remove-orphans >/dev/null 2>&1 || true
}

entrar() {
  jq -n --arg email "$ADMIN" --arg senha "$ADMIN_SENHA" '{email: $email, senha: $senha}' |
    curl -fsS --max-time 20 -H 'Content-Type: application/json' -d @- "$ENDERECO_LOCAL/api/v1/auth/login" 2>/dev/null |
    jq -r .token
}

esperar_a_aplicacao() {
  local limite=$((SECONDS + SEGUNDOS_PARA_SUBIR))
  until [ "$(curl -s -o /dev/null -w '%{http_code}' --max-time 5 "$ENDERECO_LOCAL/api/v1/acessos/eu")" = 401 ]; do
    if [ "$SECONDS" -ge "$limite" ]; then
      echo "::error::A aplicação não respondeu em ${SEGUNDOS_PARA_SUBIR}s." >&2
      compose logs --tail 40 backend frontend >&2
      return 1
    fi
    sleep 3
  done
}

consultar() {
  curl -fsS --max-time 30 -H "Authorization: Bearer $token" "$ENDERECO_LOCAL/api/v1/$1"
}

# Um identificador real de cada coleção: sem ele, o ZAP chama /{id} com um texto qualquer e só vê respostas 400.
identificadores() {
  local colecao
  for colecao in materiais listas-tecnicas lotes ordens-producao notas-fiscais tipos-ordem acessos/perfis; do
    consultar "$colecao" | jq --arg colecao "$colecao" '{($colecao): .[0].id}'
  done | jq -s add
}

# A troca de senha e as ações sobre usuários derrubariam o login da própria varredura; os testes de integração as cobrem.
preparar_contrato() {
  identificadores > "$relatorios/identificadores.json"
  jq --arg endereco "$ENDERECO_NA_REDE" --slurpfile ids "$relatorios/identificadores.json" '
    $ids[0] as $id
    | def exemplo($caminho):
        if .schema.format == "date" then (if .name | test("^(ate|fimAte)$") then "2026-12-31" else "2026-01-01" end)
        elif .schema.format != "uuid" then null
        elif .in == "path" then first($id | to_entries[] | select(.key as $c | $caminho | startswith("/api/v1/\($c)/")) | .value)
        else {materialId: "materiais", entidadeId: "materiais", ordemProducaoId: "ordens-producao",
              a: "listas-tecnicas", b: "listas-tecnicas"}[.name] as $c | $id[$c // ""]
        end;
    .servers = [{url: $endereco}]
    | del(.paths["/api/v1/acessos/minha-senha"])
    | .paths |= with_entries(select(.key | startswith("/api/v1/acessos/usuarios/{id}") | not))
    | .paths |= with_entries(.key as $caminho
        | .value |= map_values(if .parameters then .parameters |= map(exemplo($caminho) as $e
            | if $e then .example = $e else . end) else . end))
  ' docs/api/openapi.json > "$relatorios/contrato.json"
}

zap() {
  docker run --rm --network pcp-dast_default --volume "$pasta_absoluta:/zap/wrk:rw" \
    --env ZAP_AUTH_HEADER_VALUE --env ZAP_AUTH_HEADER_SITE "$ZAP" "$@"
}

# Os scripts do ZAP saem com 1 ou 2 quando há alerta e com 3 quando a varredura quebra. Quem julga alerta é o jq, abaixo.
varrer() {
  local codigo=0
  zap "$@" || codigo=$?
  if [ "$codigo" -ge 3 ]; then
    echo "::error::O ZAP não terminou a varredura (código $codigo)." >&2
    return 1
  fi
}

respostas_da_api() {
  compose logs --no-log-prefix frontend | grep -cE "\"[A-Z]+ /api/[^\"]*\" $1 " || true
}

conferir_login_da_varredura() {
  local com_login sem_login
  com_login=$(($(respostas_da_api '2[0-9][0-9]') - $1))
  sem_login=$(($(respostas_da_api 401) - $2))
  echo "API: $com_login respostas 2xx e $sem_login respostas 401 durante a varredura."
  if [ "$com_login" -lt "$MINIMO_DE_RESPOSTAS_COM_LOGIN" ] || [ "$sem_login" -gt "$com_login" ]; then
    echo "::error::O ZAP não varreu a API com login: o resultado não vale." >&2
    return 1
  fi
}

julgar() {
  local graves
  graves=$(jq -r --argjson minimo "$RISCO_MEDIO" --slurpfile excecoes "$PASTA_DAST/excecoes.json" '
    .site[].alerts[]
    | select((.riskcode | tonumber) >= $minimo)
    | select(.alertRef as $id | $excecoes[0] | any(.alerta == $id) | not)
    | "\(.riskdesc) | \(.alertRef) | \(.name) | \(.instances[0].method) \(.instances[0].uri)"
  ' "$relatorios/frontend.json" "$relatorios/api.json" | sort -u)
  if [ -n "$graves" ]; then
    echo "::error::DAST: alerta médio ou alto sem exceção registrada." >&2
    echo "$graves" >&2
    return 1
  fi
  echo "DAST: nenhum alerta médio ou alto."
}

mkdir -p "$relatorios"
# O ZAP grava com o usuário dele, que não é o do runner.
chmod 777 "$relatorios"
pasta_absoluta=$(cd "$relatorios" && (pwd -W 2>/dev/null || pwd))

trap encerrar EXIT
compose up -d --no-build
esperar_a_aplicacao

varrer zap-baseline.py -t "$ENDERECO_NA_REDE" -m 1 -T "$MINUTOS_POR_VARREDURA" -J frontend.json -r frontend.html

token=$(entrar)
if [ -n "${GITHUB_ACTIONS:-}" ]; then echo "::add-mask::$token"; fi
preparar_contrato
export ZAP_AUTH_HEADER_VALUE="Bearer $token" ZAP_AUTH_HEADER_SITE=frontend
antes_2xx=$(respostas_da_api '2[0-9][0-9]')
antes_401=$(respostas_da_api 401)
varrer zap-api-scan.py -t contrato.json -f openapi -S -T "$MINUTOS_POR_VARREDURA" -J api.json -r api.html

conferir_login_da_varredura "$antes_2xx" "$antes_401"
julgar
