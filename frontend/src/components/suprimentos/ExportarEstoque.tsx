import { useState } from 'react'
import Alert from '@mui/material/Alert'
import Button from '@mui/material/Button'
import Snackbar from '@mui/material/Snackbar'
import Tooltip from '@mui/material/Tooltip'
import DownloadIcon from '@mui/icons-material/FileDownloadOutlined'
import { useMutation } from '@tanstack/react-query'
import { pesquisarEstoque } from '../../api/estoque'
import type { FiltroEstoque, PosicaoEstoque } from '../../types'
import { baixarCsv } from '../../utils/csv'
import { estoqueEmCsv } from '../../utils/estoqueEmCsv'
import { dataLocalIso } from '../../utils/formatacao'
import { mensagemDeErroDaApi } from '../../utils/mensagensDeErro'
import { ListaIncompletaError, buscarTodasAsPaginas } from '../../utils/todasAsPaginas'

interface ExportarEstoqueProps {
  filtro: Pick<FiltroEstoque, 'busca' | 'tipo' | 'somenteComSaldo'>
  /** Aplica ao resultado inteiro os filtros e a ordem das colunas da tela. */
  aplicarColunas: (posicoes: PosicaoEstoque[]) => PosicaoEstoque[]
  desabilitado: boolean
}

const mensagem = (erro: unknown) => (erro instanceof ListaIncompletaError
  ? erro.message
  : mensagemDeErroDaApi(erro, 'Não foi possível exportar o estoque. Tente novamente.'))

/** Exporta todos os materiais da pesquisa, de todas as páginas, e não só os que estão na tela. */
export function ExportarEstoque({ filtro, aplicarColunas, desabilitado }: ExportarEstoqueProps) {
  const [andamento, setAndamento] = useState('')
  const exportacao = useMutation({
    mutationFn: async () => {
      setAndamento('')
      const posicoes = aplicarColunas(await buscarTodasAsPaginas({
        consultar: (pagina) => pesquisarEstoque({ ...filtro, ...pagina }),
        identificar: (p) => p.materialId,
        aoAvancar: (recebidos, total) => setAndamento(` ${recebidos} de ${total}`),
      }))
      if (posicoes.length === 0) throw new ListaIncompletaError('Nenhum material atende aos filtros das colunas.')
      baixarCsv(`estoque_${dataLocalIso(new Date().toISOString())}.csv`, estoqueEmCsv(posicoes))
    },
  })

  return (
    <>
      <Tooltip describeChild title="Todos os materiais da pesquisa, de todas as páginas">
        <span>
          <Button variant="outlined" startIcon={<DownloadIcon />} onClick={() => exportacao.mutate()} disabled={desabilitado || exportacao.isPending}>
            {exportacao.isPending ? `Exportando…${andamento}` : 'Exportar CSV'}
          </Button>
        </span>
      </Tooltip>
      <Snackbar open={exportacao.isError} anchorOrigin={{ vertical: 'bottom', horizontal: 'center' }}>
        <Alert severity="error" onClose={() => exportacao.reset()}>{mensagem(exportacao.error)}</Alert>
      </Snackbar>
    </>
  )
}
