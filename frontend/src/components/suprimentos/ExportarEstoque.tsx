import { useState } from 'react'
import Alert from '@mui/material/Alert'
import Button from '@mui/material/Button'
import Snackbar from '@mui/material/Snackbar'
import Stack from '@mui/material/Stack'
import Tooltip from '@mui/material/Tooltip'
import DownloadIcon from '@mui/icons-material/FileDownloadOutlined'
import { useMutation } from '@tanstack/react-query'
import { pesquisarEstoque } from '../../api/estoque'
import { TIPO_MATERIAL_LABEL, type FiltroEstoque, type PosicaoEstoque } from '../../types'
import { baixarCsv } from '../../utils/csv'
import { COLUNAS_DO_ESTOQUE, estoqueEmCsv } from '../../utils/estoqueEmCsv'
import { dataLocalIso } from '../../utils/formatacao'
import { mensagemDeErroDaApi } from '../../utils/mensagensDeErro'
import { ListaIncompletaError, buscarTodasAsPaginas } from '../../utils/todasAsPaginas'
import { ExportarPdf } from '../consulta/ExportarPdf'

interface ExportarEstoqueProps {
  filtro: Pick<FiltroEstoque, 'busca' | 'tipo' | 'somenteComSaldo' | 'abaixoDoMinimo'>
  /** Aplica ao resultado inteiro os filtros e a ordem das colunas da tela. */
  aplicarColunas: (posicoes: PosicaoEstoque[]) => PosicaoEstoque[]
  /** Os filtros das colunas em palavras, para o PDF. */
  filtrosDasColunas: string[]
  desabilitado: boolean
}

const nomeDoArquivo = (extensao: string) => `estoque_${dataLocalIso(new Date().toISOString())}.${extensao}`

const descreverPesquisa = ({ busca, tipo, somenteComSaldo, abaixoDoMinimo }: ExportarEstoqueProps['filtro']) => [
  ...(busca ? [`Código ou descrição contém "${busca}"`] : []),
  ...(tipo ? [`Tipo: ${TIPO_MATERIAL_LABEL[tipo]}`] : []),
  ...(somenteComSaldo ? ['Só com saldo'] : []),
  ...(abaixoDoMinimo ? ['Abaixo do mínimo'] : []),
]

const mensagem = (erro: unknown) =>
  erro instanceof ListaIncompletaError
    ? erro.message
    : mensagemDeErroDaApi(erro, 'Não foi possível exportar o estoque. Tente novamente.')

/** Exporta todos os materiais da pesquisa, de todas as páginas, e não só os que estão na tela. */
export function ExportarEstoque({ filtro, aplicarColunas, filtrosDasColunas, desabilitado }: ExportarEstoqueProps) {
  const [andamento, setAndamento] = useState('')
  const reunirPosicoes = async (aoAvancar: (andamento: string) => void) => {
    const posicoes = aplicarColunas(
      await buscarTodasAsPaginas({
        consultar: (pagina) => pesquisarEstoque({ ...filtro, ...pagina }),
        identificar: (p) => p.materialId,
        aoAvancar: (recebidos, total) => aoAvancar(` ${recebidos} de ${total}`),
      }),
    )
    if (posicoes.length === 0) throw new ListaIncompletaError('Nenhum material atende aos filtros das colunas.')
    return posicoes
  }
  const exportacao = useMutation({
    mutationFn: async () => {
      setAndamento('')
      baixarCsv(nomeDoArquivo('csv'), estoqueEmCsv(await reunirPosicoes(setAndamento)))
    },
  })

  return (
    <Stack direction="row" useFlexGap spacing={1} sx={{ flexWrap: 'wrap' }}>
      <Tooltip describeChild title="Todos os materiais da pesquisa, de todas as páginas">
        <span>
          <Button
            variant="outlined"
            startIcon={<DownloadIcon />}
            onClick={() => exportacao.mutate()}
            disabled={desabilitado || exportacao.isPending}
          >
            {exportacao.isPending ? `Exportando…${andamento}` : 'Exportar CSV'}
          </Button>
        </span>
      </Tooltip>
      <ExportarPdf
        relatorio="ESTOQUE"
        titulo="Estoque"
        nomeDoArquivo={nomeDoArquivo('pdf')}
        colunas={COLUNAS_DO_ESTOQUE}
        filtros={[...descreverPesquisa(filtro), ...filtrosDasColunas]}
        obterLinhas={reunirPosicoes}
        mensagemDeErro={mensagem}
        desabilitado={desabilitado}
      />
      <Snackbar open={exportacao.isError} anchorOrigin={{ vertical: 'bottom', horizontal: 'center' }}>
        <Alert severity="error" onClose={() => exportacao.reset()}>
          {mensagem(exportacao.error)}
        </Alert>
      </Snackbar>
    </Stack>
  )
}
