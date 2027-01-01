import { useId } from 'react'
import Alert from '@mui/material/Alert'
import Table from '@mui/material/Table'
import TableBody from '@mui/material/TableBody'
import TableCell from '@mui/material/TableCell'
import TableContainer from '@mui/material/TableContainer'
import TableHead from '@mui/material/TableHead'
import TableRow from '@mui/material/TableRow'
import Typography from '@mui/material/Typography'
import type { ListaTecnica } from '../../types'
import { consumoPrevisto } from '../../utils/consumoPrevisto'
import { formatarCodigoMaterial, formatarQuantidade } from '../../utils/formatacao'

interface PreviaDoConsumoProps {
  lista: ListaTecnica
  /** Quantidade da ordem; zero enquanto ainda não foi digitada. */
  quantidadeDaOrdem: number
}

/** O que a ordem vai consumir, antes de salvar. Quem calcula e grava o valor definitivo é o servidor. */
export function PreviaDoConsumo({ lista, quantidadeDaOrdem }: PreviaDoConsumoProps) {
  const idTitulo = useId()

  if (quantidadeDaOrdem < 1) {
    return (
      <Typography variant="body2" sx={{ color: 'text.secondary' }}>
        O consumo previsto aparece aqui quando a quantidade é preenchida.
      </Typography>
    )
  }

  const linhas = lista.itens.map((item) => ({
    item,
    quantidade: consumoPrevisto(item.quantidadePlanejada, lista.quantidadeBase, quantidadeDaOrdem),
  }))
  const algumArredondaParaZero = linhas.some((linha) => linha.quantidade === 0)

  return (
    <>
      <Typography id={idTitulo} variant="subtitle2">
        Consumo previsto
      </Typography>
      <TableContainer>
        <Table size="small" aria-labelledby={idTitulo}>
          <TableHead>
            <TableRow>
              <TableCell>Componente</TableCell>
              <TableCell align="right">Quantidade</TableCell>
            </TableRow>
          </TableHead>
          <TableBody>
            {linhas.map(({ item, quantidade }) => (
              <TableRow key={item.id}>
                <TableCell>
                  <Typography variant="body2" sx={{ fontWeight: 500 }}>
                    {formatarCodigoMaterial(item.componenteCodigo)}
                  </Typography>
                  <Typography variant="caption" sx={{ color: 'text.secondary' }}>
                    {item.componenteDescricao}
                  </Typography>
                </TableCell>
                <TableCell align="right" sx={{ whiteSpace: 'nowrap', fontVariantNumeric: 'tabular-nums' }}>
                  {formatarQuantidade(quantidade, item.unidadeDeMedida)}
                </TableCell>
              </TableRow>
            ))}
          </TableBody>
        </Table>
      </TableContainer>
      {algumArredondaParaZero && (
        <Alert severity="warning" sx={{ mt: 1 }}>
          Um componente arredonda para zero com esta quantidade, e a ordem será recusada. Aumente a quantidade.
        </Alert>
      )}
    </>
  )
}
