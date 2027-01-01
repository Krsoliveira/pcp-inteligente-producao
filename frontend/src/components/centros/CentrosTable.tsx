import IconButton from '@mui/material/IconButton'
import Table from '@mui/material/Table'
import TableBody from '@mui/material/TableBody'
import TableCell from '@mui/material/TableCell'
import TableContainer from '@mui/material/TableContainer'
import TableHead from '@mui/material/TableHead'
import TableRow from '@mui/material/TableRow'
import Tooltip from '@mui/material/Tooltip'
import BlockIcon from '@mui/icons-material/BlockOutlined'
import ReativarIcon from '@mui/icons-material/CheckCircleOutlined'
import EditIcon from '@mui/icons-material/EditOutlined'
import HistoryIcon from '@mui/icons-material/HistoryOutlined'
import type { CentroDeTrabalho } from '../../types'
import {
  CelulaDeCabecalho,
  LARGURA_MINIMA_DA_DESCRICAO,
  type Coluna,
  type ControleDaTabela,
} from '../consulta/TabelaInterativa'
import { SePermitido } from '../SePermitido'
import { SituacaoDoCadastroBadge } from '../StatusBadge'

export const colunasDeCentros: Coluna<CentroDeTrabalho>[] = [
  { chave: 'nome', rotulo: 'Nome', valor: (c) => c.nome },
  { chave: 'descricao', rotulo: 'Descrição', valor: (c) => c.descricao ?? '' },
  { chave: 'situacao', rotulo: 'Situação', valor: (c) => (c.ativo ? 'Ativo' : 'Inativo') },
]

export type AcaoDoCentro = 'editar' | 'situacao' | 'historico'

interface CentrosTableProps {
  centros: CentroDeTrabalho[]
  controle: ControleDaTabela<CentroDeTrabalho>
  onAcao: (acao: AcaoDoCentro, centro: CentroDeTrabalho) => void
}

export function CentrosTable({ centros, controle, onAcao }: CentrosTableProps) {
  return (
    <TableContainer>
      <Table size="small">
        <TableHead>
          <TableRow>
            <CelulaDeCabecalho chave="nome" rotulo="Nome" controle={controle} />
            <CelulaDeCabecalho chave="descricao" rotulo="Descrição" controle={controle} />
            <CelulaDeCabecalho chave="situacao" rotulo="Situação" controle={controle} />
            <TableCell align="right">Ações</TableCell>
          </TableRow>
        </TableHead>
        <TableBody>
          {centros.map((c) => (
            <TableRow key={c.id} hover>
              <TableCell sx={{ fontWeight: 600, overflowWrap: 'anywhere', minWidth: LARGURA_MINIMA_DA_DESCRICAO }}>
                {c.nome}
              </TableCell>
              <TableCell
                sx={{ color: 'text.secondary', overflowWrap: 'anywhere', minWidth: LARGURA_MINIMA_DA_DESCRICAO }}
              >
                {c.descricao || '—'}
              </TableCell>
              <TableCell>
                <SituacaoDoCadastroBadge ativo={c.ativo} />
              </TableCell>
              <TableCell align="right" sx={{ whiteSpace: 'nowrap' }}>
                <SePermitido qualquer={['AUDITORIA_VISUALIZAR']}>
                  <Tooltip title="Ver histórico">
                    <IconButton
                      size="small"
                      onClick={() => onAcao('historico', c)}
                      aria-label={`Ver histórico do centro ${c.nome}`}
                    >
                      <HistoryIcon fontSize="small" />
                    </IconButton>
                  </Tooltip>
                </SePermitido>
                <SePermitido qualquer={['CENTRO_EDITAR']}>
                  <Tooltip title="Editar">
                    <IconButton size="small" onClick={() => onAcao('editar', c)} aria-label={`Editar centro ${c.nome}`}>
                      <EditIcon fontSize="small" />
                    </IconButton>
                  </Tooltip>
                </SePermitido>
                <SePermitido qualquer={['CENTRO_DESATIVAR']}>
                  <Tooltip title={c.ativo ? 'Desativar' : 'Reativar'}>
                    <IconButton
                      size="small"
                      onClick={() => onAcao('situacao', c)}
                      aria-label={`${c.ativo ? 'Desativar' : 'Reativar'} centro ${c.nome}`}
                    >
                      {c.ativo ? <BlockIcon fontSize="small" /> : <ReativarIcon fontSize="small" />}
                    </IconButton>
                  </Tooltip>
                </SePermitido>
              </TableCell>
            </TableRow>
          ))}
        </TableBody>
      </Table>
    </TableContainer>
  )
}
