import { useNavigate } from 'react-router-dom'
import Box from '@mui/material/Box'
import Checkbox from '@mui/material/Checkbox'
import Table from '@mui/material/Table'
import TableBody from '@mui/material/TableBody'
import TableCell from '@mui/material/TableCell'
import TableContainer from '@mui/material/TableContainer'
import TableHead from '@mui/material/TableHead'
import TableRow from '@mui/material/TableRow'
import Tooltip from '@mui/material/Tooltip'
import Typography from '@mui/material/Typography'
import WarningAmberIcon from '@mui/icons-material/WarningAmber'
import { LinkDaLinha } from '../consulta/LinkDaLinha'
import { CelulaDeCabecalho, type Coluna, type ControleDaTabela } from '../consulta/TabelaInterativa'
import { StatusLoteBadge, rotuloDoStatusDeLote } from '../StatusBadge'
import { avisoDeValidade, formatarCodigoMaterial, formatarData, formatarQuantidade } from '../../utils/formatacao'
import type { SelecaoDeLinhas } from '../../hooks/useSelecaoDeLinhas'
import type { Lote, Material } from '../../types'

interface TabelaLotesProps {
  lotes: Lote[]
  /** Mostra a coluna de material (itens de uma nota) ou a de origem (lotes de um material). */
  coluna: 'material' | 'origem'
  /** De onde vem o nome do material quando o próprio lote não o traz. */
  materialPorId?: Map<string, Material>
  /** Quando informado, o cabeçalho ordena e filtra por coluna (tela de resultados). */
  controle?: ControleDaTabela<Lote>
  /** Quando informada, cada linha ganha uma caixa de seleção. */
  selecao?: SelecaoDeLinhas
}

/** Colunas que a tela de resultados ordena e filtra; o texto é o que aparece na célula. */
export const colunasDeLotes: Coluna<Lote>[] = [
  { chave: 'lote', rotulo: 'Lote', valor: (l) => l.numeroLote },
  {
    chave: 'material',
    rotulo: 'Material',
    valor: (l) => l.materialCodigo,
    texto: (l) => `${formatarCodigoMaterial(l.materialCodigo)} · ${l.materialDescricao ?? ''}`,
  },
  {
    chave: 'saldo',
    rotulo: 'Saldo / Qtd',
    valor: (l) => l.saldo,
    texto: (l) => `${formatarQuantidade(l.saldo)} / ${formatarQuantidade(l.quantidade, l.unidadeDeMedida)}`,
  },
  {
    chave: 'fabricacao',
    rotulo: 'Fabricação',
    valor: (l) => l.dataFabricacao,
    texto: (l) => formatarData(l.dataFabricacao),
  },
  { chave: 'validade', rotulo: 'Validade', valor: (l) => l.dataValidade, texto: (l) => formatarData(l.dataValidade) },
  { chave: 'status', rotulo: 'Status', valor: (l) => rotuloDoStatusDeLote(l.status) },
]

/**
 * Seis colunas, mais a caixa de seleção, dentro do cartão de 8/12 da nota fiscal: com o espaçamento lateral padrão e a
 * descrição em 140 px, a tabela rolava e o selo de status cortava. O código do material (11 dígitos) cabe em 100 px; a
 * descrição quebra em mais linhas, e nada fica escondido.
 */
const LARGURA_MINIMA_DO_MATERIAL = 100

/** Lotes clicáveis (→ detalhe do lote), com saldo, validade e status. */
export function TabelaLotes({ lotes, coluna, materialPorId, controle, selecao }: TabelaLotesProps) {
  const navigate = useNavigate()
  return (
    <TableContainer>
      <Table size="small" sx={{ '& th': { whiteSpace: 'nowrap' }, '& th, & td': { px: 1.5 } }}>
        <TableHead>
          <TableRow>
            {selecao && (
              <TableCell padding="checkbox">
                <Checkbox
                  size="small"
                  checked={selecao.total > 0 && selecao.quantidade === selecao.total}
                  indeterminate={selecao.quantidade > 0 && selecao.quantidade < selecao.total}
                  onChange={selecao.alternarTodas}
                  slotProps={{ input: { 'aria-label': 'Marcar todos os lotes da tela' } }}
                />
              </TableCell>
            )}
            <CelulaDeCabecalho chave="lote" rotulo="Lote" controle={controle} />
            <CelulaDeCabecalho
              chave={coluna}
              rotulo={coluna === 'material' ? 'Material' : 'Origem'}
              controle={controle}
            />
            <CelulaDeCabecalho chave="saldo" rotulo="Saldo / Qtd" controle={controle} align="right" />
            <CelulaDeCabecalho chave="fabricacao" rotulo="Fabricação" controle={controle} />
            <CelulaDeCabecalho chave="validade" rotulo="Validade" controle={controle} />
            <CelulaDeCabecalho chave="status" rotulo="Status" controle={controle} />
          </TableRow>
        </TableHead>
        <TableBody>
          {lotes.map((lote) => {
            const aviso = avisoDeValidade(lote)
            const corDoAviso = aviso?.vencido ? 'error.main' : 'warning.main'
            const material = materialPorId?.get(lote.materialId)
            const codigo = lote.materialCodigo ?? material?.codigo
            const descricao = lote.materialDescricao ?? material?.descricao
            return (
              <TableRow
                key={lote.id}
                hover
                onClick={() => navigate(`/lotes/${lote.id}`)}
                sx={{ cursor: 'pointer' }}
                selected={selecao?.marcada(lote.id)}
              >
                {selecao && (
                  // A linha abre o lote: sem parar o clique aqui, errar a caixa por pouco sairia da tela.
                  <TableCell padding="checkbox" onClick={(e) => e.stopPropagation()} sx={{ cursor: 'default' }}>
                    <Checkbox
                      size="small"
                      checked={selecao.marcada(lote.id)}
                      onChange={() => selecao.alternar(lote.id)}
                      slotProps={{ input: { 'aria-label': `Marcar o lote ${lote.numeroLote}` } }}
                    />
                  </TableCell>
                )}
                <TableCell>
                  <LinkDaLinha para={`/lotes/${lote.id}`} monoespacado>
                    {lote.numeroLote}
                  </LinkDaLinha>
                </TableCell>
                <TableCell>
                  {coluna === 'material' ? (
                    <Typography variant="body2" sx={{ overflowWrap: 'anywhere', minWidth: LARGURA_MINIMA_DO_MATERIAL }}>
                      {formatarCodigoMaterial(codigo)}
                      <Typography component="span" variant="caption" sx={{ color: 'text.secondary' }}>
                        {descricao ? ` · ${descricao}` : ''}
                      </Typography>
                    </Typography>
                  ) : lote.origem === 'COMPRA' ? (
                    <Tooltip title={`Fornecedor: ${lote.fornecedor}`}>
                      <Typography variant="body2" noWrap>
                        Compra · NF {lote.notaFiscal}
                      </Typography>
                    </Tooltip>
                  ) : (
                    <Typography variant="body2" sx={{ color: 'text.secondary' }}>
                      Produção
                    </Typography>
                  )}
                </TableCell>
                <TableCell align="right">
                  <Typography variant="body2" noWrap>
                    <strong>{formatarQuantidade(lote.saldo)}</strong>
                    {` / ${formatarQuantidade(lote.quantidade, lote.unidadeDeMedida)}`}
                  </Typography>
                </TableCell>
                <TableCell>
                  <Typography variant="body2" sx={{ color: 'text.secondary' }}>
                    {formatarData(lote.dataFabricacao)}
                  </Typography>
                </TableCell>
                <TableCell>
                  <Box sx={{ display: 'flex', alignItems: 'center', gap: 0.75 }}>
                    <Typography
                      variant="body2"
                      sx={{ color: aviso ? corDoAviso : 'text.secondary', fontWeight: aviso ? 600 : 400 }}
                    >
                      {formatarData(lote.dataValidade)}
                    </Typography>
                    {aviso && (
                      <Tooltip title={aviso.texto}>
                        <WarningAmberIcon sx={{ fontSize: 14, color: corDoAviso }} />
                      </Tooltip>
                    )}
                  </Box>
                </TableCell>
                <TableCell>
                  <StatusLoteBadge status={lote.status} />
                </TableCell>
              </TableRow>
            )
          })}
        </TableBody>
      </Table>
    </TableContainer>
  )
}
