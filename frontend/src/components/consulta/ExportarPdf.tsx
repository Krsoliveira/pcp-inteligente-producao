import { useState } from 'react'
import Button from '@mui/material/Button'
import PictureAsPdfIcon from '@mui/icons-material/PictureAsPdfOutlined'
import { useMutation } from '@tanstack/react-query'
import { baixarArquivo } from '../../utils/baixarArquivo'
import { textoParaLeitura, type ColunaDeExportacao } from '../../utils/colunasDeExportacao'
import type { LayoutDeRelatorio, RelatorioComLayout } from '../../types'
import { formatarDataHora } from '../../utils/formatacao'
import { aplicarLayout, chavesMarcadas, todasAsColunas } from '../../utils/layoutDeColunas'
import type { Orientacao } from '../../utils/pdf'
import { JanelaDePdf } from './JanelaDePdf'
import { LayoutsSalvos } from './LayoutsSalvos'

interface ExportarPdfProps<T> {
  relatorio: RelatorioComLayout
  titulo: string
  nomeDoArquivo: string
  colunas: ColunaDeExportacao<T>[]
  /** Os filtros aplicados, como a pessoa os lê. */
  filtros: string[]
  /** Todas as linhas do resultado, e não só as da página visível. */
  obterLinhas: (aoAvancar: (andamento: string) => void) => T[] | Promise<T[]>
  mensagemDeErro: (erro: unknown) => string
  desabilitado: boolean
}

/** Tempo para o navegador mostrar "Gerando PDF…" antes de a montagem ocupar a página. */
const PAUSA_PARA_DESENHAR_MS = 50
const ORIENTACAO_INICIAL: Orientacao = 'PAISAGEM'

/** Botão que abre a escolha de colunas e gera o PDF no navegador. A escolha vale enquanto a tela estiver aberta. */
export function ExportarPdf<T>({
  relatorio,
  titulo,
  nomeDoArquivo,
  colunas,
  filtros,
  obterLinhas,
  mensagemDeErro,
  desabilitado,
}: ExportarPdfProps<T>) {
  const [aberta, setAberta] = useState(false)
  const [escolha, setEscolha] = useState(() => todasAsColunas(colunas))
  const [orientacao, setOrientacao] = useState(ORIENTACAO_INICIAL)
  const [layout, setLayout] = useState<LayoutDeRelatorio | null>(null)
  const [andamento, setAndamento] = useState('')

  const geracao = useMutation({
    mutationFn: async () => {
      setAndamento('')
      const escolhidas = escolha.filter((e) => e.marcada).flatMap((e) => colunas.filter((c) => c.chave === e.chave))
      const itens = await obterLinhas(setAndamento)
      setAndamento('')
      const { montarPdf } = await import('../../utils/pdf')
      await new Promise((continuar) => setTimeout(continuar, PAUSA_PARA_DESENHAR_MS))
      baixarArquivo(
        nomeDoArquivo,
        montarPdf({
          titulo,
          filtros,
          orientacao,
          colunas: escolhidas,
          emitidoEm: formatarDataHora(new Date().toISOString()),
          linhas: itens.map((item) => escolhidas.map((c) => textoParaLeitura(c.valor(item)))),
        }),
      )
    },
    onSuccess: () => setAberta(false),
  })
  const marcadas = chavesMarcadas(escolha)
  const mudouOLayout =
    layout !== null &&
    (orientacao !== layout.orientacao || marcadas.join() !== chavesMarcadas(aplicarLayout(colunas, layout)).join())
  const aplicar = (novo: LayoutDeRelatorio | null) => {
    setLayout(novo)
    setEscolha(novo ? aplicarLayout(colunas, novo) : todasAsColunas(colunas))
    setOrientacao(novo?.orientacao ?? ORIENTACAO_INICIAL)
  }
  const abrir = () => {
    geracao.reset()
    setAberta(true)
  }

  return (
    <>
      <Button variant="outlined" startIcon={<PictureAsPdfIcon />} onClick={abrir} disabled={desabilitado}>
        Exportar PDF
      </Button>
      {aberta && (
        <JanelaDePdf
          layouts={
            <LayoutsSalvos
              relatorio={relatorio}
              colunas={marcadas}
              orientacao={orientacao}
              escolhido={layout}
              mudou={mudouOLayout}
              onAplicar={aplicar}
              onEscolhido={setLayout}
              desabilitado={geracao.isPending}
            />
          }
          colunas={escolha}
          onColunas={setEscolha}
          orientacao={orientacao}
          onOrientacao={setOrientacao}
          gerando={geracao.isPending}
          andamento={`Gerando PDF…${andamento}`}
          erro={geracao.isError ? mensagemDeErro(geracao.error) : null}
          onGerar={() => geracao.mutate()}
          onFechar={() => setAberta(false)}
        />
      )}
    </>
  )
}
