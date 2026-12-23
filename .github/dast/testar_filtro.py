"""Prova do filtro da regra 10062: python3 -B .github/dast/testar_filtro.py (precisa do jq). Os cartões são números de teste."""
import json
import subprocess
import tempfile
import unittest
from pathlib import Path

from gancho_zap import conferir, so_aparece_em_uuid

PASTA = Path(__file__).parent
TRECHO = "563823635120"
UUID = f"0b5c1f7e-3d2a-4c1b-9f00-{TRECHO}"
CARTAO = "4111111111111111"
ROTA = "http://frontend:8080/api/v1/ordens-producao"


def alerta(numero, resposta, uri=ROTA):
    return {"pluginId": "10062", "method": "GET", "url": uri, "evidence": numero, "resposta": resposta}


def conferidos(alertas):
    return conferir(alertas, lambda a: a["resposta"])


def restantes(relatados, cartoes, regra="10062"):
    """Passa o relatório pelo alertas.jq, como o dast.sh, e devolve os números que ainda reprovam."""
    ocorrencias = [{"method": a["method"], "uri": a["url"], "evidence": a["evidence"]} for a in relatados]
    relatorio = {"site": [{"alerts": [{"alertRef": regra, "riskcode": "3", "instances": ocorrencias}]}]}
    with tempfile.TemporaryDirectory() as pasta:
        for nome, conteudo in {"relatorio": relatorio, "cartoes": cartoes, "excecoes": []}.items():
            Path(pasta, nome).write_text(json.dumps(conteudo), encoding="utf-8")
        saida = subprocess.run(
            ["jq", "-c", "--argjson", "minimo", "2", "--slurpfile", "excecoes", str(Path(pasta, "excecoes")),
             "--slurpfile", "cartoes", str(Path(pasta, "cartoes")), "-f", str(PASTA / "alertas.jq"),
             str(Path(pasta, "relatorio"))],
            check=True, capture_output=True, text=True, timeout=30).stdout
    return [ocorrencia["evidence"] for linha in saida.splitlines() for ocorrencia in json.loads(linha)["instances"]]


class FiltroDeCartaoTest(unittest.TestCase):

    def reprova(self, *alertas, sem_prova=1):
        """Sobra ocorrência sem prova, que o dast.sh reprova, e o relatório continua com todas."""
        cartoes = conferidos(alertas)
        self.assertEqual(sem_prova, len(cartoes["sem_prova"]))
        self.assertEqual([a["evidence"] for a in alertas], restantes(alertas, cartoes))

    def test_trecho_de_uuid_nao_reprova(self):
        alertas = [alerta(TRECHO, f'[{{"id":"{UUID}","pai":"{UUID}"}}]')]
        cartoes = conferidos(alertas)
        self.assertEqual([], cartoes["sem_prova"])
        self.assertEqual([], restantes(alertas, cartoes))

    def test_cartao_fora_de_uuid_reprova(self):
        self.reprova(alerta(CARTAO, f'{{"id":"{UUID}","obs":"{CARTAO}"}}'))

    def test_uuid_e_cartao_na_mesma_resposta_reprova(self):
        resposta = f'{{"id":"{UUID}","obs":"{CARTAO}"}}'
        self.reprova(alerta(TRECHO, resposta), alerta(CARTAO, resposta))

    def test_mesmo_numero_dentro_e_fora_do_uuid_reprova(self):
        self.reprova(alerta(TRECHO, f'{{"id":"{UUID}","obs":"{TRECHO}"}}'))

    def test_mesma_rota_com_uma_resposta_sem_prova_reprova(self):
        falsa, sem_prova = alerta(TRECHO, UUID), alerta(TRECHO, f'"{TRECHO}"')
        self.reprova(falsa, sem_prova)
        self.reprova(sem_prova, falsa)

    def test_sem_evidencia_ou_sem_resposta_reprova(self):
        self.reprova(alerta("", UUID))
        self.reprova(alerta(TRECHO, ""))
        self.reprova(alerta(TRECHO, '{"id":1}'))

    def test_cartao_omitido_pelo_relatorio_impede_o_descarte(self):
        falsa, cartao = alerta(TRECHO, UUID), alerta(CARTAO, CARTAO)
        self.assertEqual([TRECHO], restantes([falsa], conferidos([falsa, cartao])))

    def test_ocorrencia_que_o_gancho_nao_viu_reprova(self):
        falsa, outra = alerta(TRECHO, UUID), alerta(TRECHO, UUID, uri="http://frontend:8080/outra")
        self.assertEqual([TRECHO], restantes([falsa, outra], conferidos([falsa])))

    def test_o_descarte_vale_so_para_a_regra_10062(self):
        falsa = alerta(TRECHO, UUID)
        self.assertEqual([TRECHO], restantes([falsa], conferidos([falsa]), regra="40018"))
        self.assertEqual({"falsos": [], "sem_prova": []}, conferidos([{**falsa, "pluginId": "40018"}]))

    def test_o_numero_sem_prova_nao_vai_para_o_arquivo(self):
        self.assertNotIn(CARTAO, json.dumps(conferidos([alerta(CARTAO, CARTAO)])))

    def test_numero_que_passa_dos_limites_do_uuid_nao_e_comprovado(self):
        self.assertFalse(so_aparece_em_uuid(f"{TRECHO}-4111", f"{UUID}-4111"))
        self.assertFalse(so_aparece_em_uuid(f"{TRECHO} 4111", f"{UUID} 4111"))
        self.assertFalse(so_aparece_em_uuid(TRECHO, f"{UUID}4111"))


if __name__ == "__main__":
    unittest.main()
