"""Gancho do ZAP (ADR-0040): prova quando a regra 10062 confundiu um trecho de UUID com número de cartão.

O relatório do ZAP traz só o número acusado e, às vezes, omite ocorrências desta regra. Antes de o ZAP encerrar, este
gancho percorre a lista completa de alertas, lê cada resposta e separa as ocorrências falsas das que não têm prova. O
dast.sh reprova se sobrar uma sem prova; só quando todas são falsas o alertas.jq as descarta.
"""
import json
import re

REGRA_DE_DADO_PESSOAL = "10062"
ARQUIVO = "/zap/wrk/cartoes.json"
UUID = re.compile(r"(?<![0-9A-Za-z-])[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}(?![0-9A-Za-z-])")


def so_aparece_em_uuid(numero, resposta):
    """Todas as aparições do número estão inteiras dentro de um UUID?"""
    if not numero or not resposta:
        return False
    uuids = [achado.span() for achado in UUID.finditer(resposta)]
    # O (?=...) também acha aparições que se sobrepõem.
    inicios = [achado.start() for achado in re.finditer(f"(?={re.escape(numero)})", resposta)]
    return bool(inicios) and all(
        any(comeco <= inicio and inicio + len(numero) <= fim for comeco, fim in uuids) for inicio in inicios
    )


def conferir(alertas, ler_resposta):
    """Separa as ocorrências. A mesma rota com o mesmo número só é falsa se todas as respostas dela comprovarem."""
    provas = {}
    for alerta in alertas:
        if alerta.get("pluginId") != REGRA_DE_DADO_PESSOAL:
            continue
        ocorrencia = (alerta.get("method"), alerta.get("url"), alerta.get("evidence"))
        provado = so_aparece_em_uuid(alerta.get("evidence"), ler_resposta(alerta))
        provas[ocorrencia] = provas.get(ocorrencia, True) and provado
    return {
        "falsos": [{"method": metodo, "uri": uri, "evidence": numero}
                   for (metodo, uri, numero), provado in provas.items() if provado],
        # Sem o número: pode ser um cartão de verdade, e o log do CI é público.
        "sem_prova": [{"method": metodo, "uri": uri} for (metodo, uri, _), provado in provas.items() if not provado],
    }


def zap_pre_shutdown(zap):
    """Chamado pelo zap-api-scan.py depois de gravar os relatórios."""
    try:
        resultado = conferir(zap.core.alerts(), lambda alerta: zap.core.message(alerta["messageId"])["responseBody"])
    except Exception as erro:  # Sem o arquivo, o dast.sh reprova. O texto do erro pode ter dado da resposta: só o tipo.
        print(f"Não foi possível conferir a regra {REGRA_DE_DADO_PESSOAL}: {type(erro).__name__}.")
        return
    with open(ARQUIVO, "w", encoding="utf-8") as saida:
        json.dump(resultado, saida)
