#!/usr/bin/env bash
# DAST (ADR-0040): sobe as imagens de produção com dados sintéticos e passa o ZAP, com login, em ambiente descartável.
#   passivo: frontend e API, sem enviar ataque; reprova alerta médio ou alto.
#   ativo:   ataca a API; reprova alerta alto. O detalhe fica só na pasta e no SARIF, porque o log do CI é público.
# Uso: dast.sh passivo|ativo <pasta-dos-relatorios>   (precisa das imagens pcp-backend:ci e pcp-frontend:ci)
# Exceções, com motivo: .github/dast/excecoes.json
set -euo pipefail

if [ "$#" -ne 2 ] || { [ "$1" != passivo ] && [ "$1" != ativo ]; }; then
  echo "uso: $0 passivo|ativo <pasta-dos-relatorios>" >&2
  exit 2
fi
modo=$1
relatorios=$2

ZAP=ghcr.io/zaproxy/zaproxy:2.17.1@sha256:d0fa70b1d435b883ed66ab97f8b50a5406dc75e9fbaeef80a8884293c8f9437c
PASTA_DAST=.github/dast
ENDERECO_LOCAL=http://127.0.0.1:8089
ENDERECO_NA_REDE=http://frontend:8080
ADMIN=admin@pcp.local
RISCO_MEDIO=2
RISCO_ALTO=3
MINIMO_DE_RESPOSTAS_COM_LOGIN=25
SEGUNDOS_PARA_SUBIR=240
# A aplicação aceita 5 tentativas de login por minuto.
SEGUNDOS_ENTRE_LOGINS=15
MINUTOS_POR_VARREDURA=5
MINUTOS_DE_ATAQUE=40
TENTATIVAS_DE_LOGIN_NO_ATAQUE=100000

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

# Espera pelo login, e não pela porta: a API responde antes de a carga de dados terminar e o administrador existir.
esperar_o_login() {
  local limite=$((SECONDS + SEGUNDOS_PARA_SUBIR))
  until token=$(entrar) && [ -n "$token" ]; do
    if [ "$SECONDS" -ge "$limite" ]; then
      echo "::error::Não foi possível entrar na aplicação em ${SEGUNDOS_PARA_SUBIR}s." >&2
      compose logs --tail 40 backend frontend >&2
      return 1
    fi
    sleep "$SEGUNDOS_ENTRE_LOGINS"
  done
}

consultar() {
  curl -fsS --max-time 30 -H "Authorization: Bearer $token" "$ENDERECO_LOCAL/api/v1/$1"
}

# Um identificador real de cada coleção: sem ele, o ZAP manda um texto qualquer e só vê respostas 400.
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
    def exemplo_do_campo($nome):
        if .format == "date" then "2026-06-30"
        elif $nome == "cor" then "#336699"
        elif $nome == "unidadeDeMedida" then "KG"
        elif .format == "uuid" then
          {materialId: "materiais", materialComponenteId: "materiais", listaTecnicaId: "listas-tecnicas", loteId: "lotes",
           tipoOrdemId: "tipos-ordem", perfilId: "acessos/perfis"}[$nome] as $c | $id[$c // ""]
        else null end;
    .servers = [{url: $endereco}]
    | .components.schemas |= map_values(if .properties then .properties |= with_entries(.key as $nome
        | .value |= (exemplo_do_campo($nome) as $e | if $e then .example = $e else . end)) else . end)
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
  compose logs --no-log-prefix frontend | grep -cE "\"${2:-[A-Z]+} /api/[^\"]*\" $1 " || true
}

conferir_login_da_varredura() {
  local com_login sem_login
  com_login=$(($(respostas_da_api '2[0-9][0-9]') - $1))
  sem_login=$(($(respostas_da_api 401) - $2))
  echo "API: $com_login respostas 2xx e $sem_login respostas 401 durante a varredura."
  echo "Escritas aceitas (2xx) desde a subida: $(respostas_da_api '2[0-9][0-9]' '(POST|PUT|PATCH|DELETE)')."
  if [ "$com_login" -lt "$MINIMO_DE_RESPOSTAS_COM_LOGIN" ] || [ "$sem_login" -gt "$com_login" ]; then
    echo "::error::O ZAP não varreu a API com login: o resultado não vale." >&2
    return 1
  fi
}

# Alertas a partir do risco dado, um JSON por linha. O que fica de fora, e por quê, está no alertas.jq.
alertas() {
  local minimo=$1
  shift
  jq -c --argjson minimo "$minimo" --slurpfile excecoes "$PASTA_DAST/excecoes.json" \
    --slurpfile cartoes "$relatorios/cartoes.json" -f "$PASTA_DAST/alertas.jq" "$@"
}

# O relatório do ZAP às vezes omite ocorrências da regra 10062: quem decide é a lista completa, conferida pelo gancho.
julgar_cartoes() {
  local falsos sem_prova
  falsos=$(jq '.falsos | length' "$relatorios/cartoes.json")
  sem_prova=$(jq '.sem_prova | length' "$relatorios/cartoes.json")
  if [ "$sem_prova" -gt 0 ]; then
    echo "::error::DAST: $sem_prova número(s) com formato de cartão (regra 10062) sem prova de ser trecho de UUID." >&2
    if [ "$modo" = passivo ]; then jq -r '.sem_prova[] | "\(.method) \(.uri)"' "$relatorios/cartoes.json" >&2; fi
    return 1
  fi
  if [ "$falsos" -gt 0 ]; then
    echo "DAST: $falsos alerta(s) de cartão (regra 10062) sem efeito: o número é trecho de um UUID da resposta."
  fi
}

julgar_passivo() {
  local graves
  graves=$(alertas "$RISCO_MEDIO" "$relatorios/frontend.json" "$relatorios/api.json" |
    jq -r '"\(.riskdesc) | \(.alertRef) | \(.name) | \(.instances[0].method) \(.instances[0].uri)"' | sort -u)
  if [ -n "$graves" ]; then
    echo "::error::DAST: alerta médio ou alto sem exceção registrada." >&2
    echo "$graves" >&2
    return 1
  fi
  echo "DAST: nenhum alerta médio ou alto."
}

# O Code Scanning exige um arquivo do repositório como local; o contrato é o que descreve a rota atacada.
gerar_sarif() {
  alertas "$RISCO_MEDIO" "$relatorios/api.json" | jq -s '{
    version: "2.1.0",
    "$schema": "https://json.schemastore.org/sarif-2.1.0.json",
    runs: [{
      tool: {driver: {name: "ZAP", rules: (unique_by(.alertRef) | map({
        id: .alertRef,
        shortDescription: {text: .name},
        help: {text: ((.solution // "") | gsub("<[^>]*>"; "") | if . == "" then "Sem orientação do ZAP." else . end)},
        properties: {tags: ["security"], "security-severity": (if .riskcode == "3" then "8.0" else "5.0" end)}
      }))}},
      results: [.[] | . as $alerta | .instances[] | {
        ruleId: $alerta.alertRef,
        level: (if $alerta.riskcode == "3" then "error" else "warning" end),
        message: {text: "\($alerta.name): \(.method) \(.uri) (parâmetro: \(.param), ataque: \(.attack))"},
        locations: [{physicalLocation: {artifactLocation: {uri: "docs/api/openapi.json"}, region: {startLine: 1}}}],
        partialFingerprints: {rota: "\($alerta.alertRef) \(.method) \(.uri | split("?")[0]) \(.param)"}
      }]
    }]
  }' > "$relatorios/dast.sarif"
}

julgar_ativo() {
  local altos
  altos=$(alertas "$RISCO_ALTO" "$relatorios/api.json" | wc -l)
  if [ "$altos" -gt 0 ]; then
    echo "::error::DAST ativo: $altos tipo(s) de alerta alto. O detalhe está em Security > Code scanning." >&2
    return 1
  fi
  echo "DAST ativo: nenhum alerta alto."
}

varrer_api() {
  local antes_2xx antes_401
  antes_2xx=$(respostas_da_api '2[0-9][0-9]')
  antes_401=$(respostas_da_api 401)
  rm -f "$relatorios/cartoes.json"
  cp "$PASTA_DAST/gancho_zap.py" "$relatorios/"
  varrer zap-api-scan.py -t contrato.json -f openapi -T "$MINUTOS_POR_VARREDURA" -J api.json -r api.html \
    --hook /zap/wrk/gancho_zap.py "$@"
  if [ ! -s "$relatorios/cartoes.json" ]; then
    echo "::error::O gancho do ZAP não conferiu os números de cartão: o resultado não vale." >&2
    return 1
  fi
  conferir_login_da_varredura "$antes_2xx" "$antes_401"
}

mkdir -p "$relatorios"
# O ZAP grava com o usuário dele, que não é o do runner.
chmod 777 "$relatorios"
pasta_absoluta=$(cd "$relatorios" && (pwd -W 2>/dev/null || pwd))

# Com o limite normal, o ataque ao login mediria só o limitador (429).
if [ "$modo" = ativo ]; then export LIMITE_DE_LOGIN=$TENTATIVAS_DE_LOGIN_NO_ATAQUE; fi

trap encerrar EXIT
compose up -d --no-build
esperar_o_login
if [ -n "${GITHUB_ACTIONS:-}" ]; then echo "::add-mask::$token"; fi

if [ "$modo" = passivo ]; then
  varrer zap-baseline.py -t "$ENDERECO_NA_REDE" -m 1 -T "$MINUTOS_POR_VARREDURA" -J frontend.json -r frontend.html
fi

preparar_contrato
export ZAP_AUTH_HEADER_VALUE="Bearer $token" ZAP_AUTH_HEADER_SITE=frontend

if [ "$modo" = passivo ]; then
  varrer_api -S
  julgar_cartoes
  julgar_passivo
else
  # A saída do ZAP lista as rotas com alerta: vai para arquivo, não para o log público.
  varrer_api -z "-config scanner.maxScanDurationInMins=$MINUTOS_DE_ATAQUE" > "$relatorios/zap.log"
  tail -n 2 "$relatorios/zap.log"
  gerar_sarif
  julgar_cartoes
  julgar_ativo
fi
