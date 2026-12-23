# Alertas a partir do risco $minimo, sem os que têm exceção registrada e sem os cartões que o gancho_zap.py provou serem
# trecho de UUID. Havendo uma ocorrência sem prova, nenhuma é descartada.
def falso_cartao: {method, uri, evidence} as $ocorrencia
  | $cartoes[0] | (.sem_prova | length == 0) and (.falsos | any(. == $ocorrencia));

.site[].alerts[]
| select((.riskcode | tonumber) >= $minimo)
| select(.alertRef as $id | $excecoes[0] | any(.alerta == $id) | not)
| if .alertRef == "10062"
  then .instances |= map(select(falso_cartao | not)) | select(.instances | length > 0)
  else . end
