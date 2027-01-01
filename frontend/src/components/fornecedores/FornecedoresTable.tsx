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
import type { Fornecedor } from '../../types'
import { formatarCnpj } from '../../utils/cnpj'
import {
  CelulaDeCabecalho,
  LARGURA_MINIMA_DA_DESCRICAO,
  type Coluna,
  type ControleDaTabela,
} from '../consulta/TabelaInterativa'
import { SePermitido } from '../SePermitido'
import { SituacaoDoCadastroBadge } from '../StatusBadge'

export const colunasDeFornecedores: Coluna<Fornecedor>[] = [
  { chave: 'nome', rotulo: 'Nome', valor: (f) => f.nome },
  { chave: 'cnpj', rotulo: 'CNPJ', valor: (f) => (f.cnpj ? formatarCnpj(f.cnpj) : '') },
  { chave: 'situacao', rotulo: 'Situação', valor: (f) => (f.ativo ? 'Ativo' : 'Inativo') },
]

export type AcaoDoFornecedor = 'editar' | 'situacao' | 'historico'

interface FornecedoresTableProps {
  fornecedores: Fornecedor[]
  controle: ControleDaTabela<Fornecedor>
  onAcao: (acao: AcaoDoFornecedor, fornecedor: Fornecedor) => void
}

export function FornecedoresTable({ fornecedores, controle, onAcao }: FornecedoresTableProps) {
  return (
    <TableContainer>
      <Table size="small">
        <TableHead>
          <TableRow>
            <CelulaDeCabecalho chave="nome" rotulo="Nome" controle={controle} />
            <CelulaDeCabecalho chave="cnpj" rotulo="CNPJ" controle={controle} />
            <CelulaDeCabecalho chave="situacao" rotulo="Situação" controle={controle} />
            <TableCell align="right">Ações</TableCell>
          </TableRow>
        </TableHead>
        <TableBody>
          {fornecedores.map((f) => (
            <TableRow key={f.id} hover>
              <TableCell sx={{ fontWeight: 600, overflowWrap: 'anywhere', minWidth: LARGURA_MINIMA_DA_DESCRICAO }}>
                {f.nome}
              </TableCell>
              <TableCell sx={{ color: 'text.secondary', whiteSpace: 'nowrap', fontVariantNumeric: 'tabular-nums' }}>
                {f.cnpj ? formatarCnpj(f.cnpj) : '—'}
              </TableCell>
              <TableCell>
                <SituacaoDoCadastroBadge ativo={f.ativo} />
              </TableCell>
              <TableCell align="right" sx={{ whiteSpace: 'nowrap' }}>
                <SePermitido qualquer={['AUDITORIA_VISUALIZAR']}>
                  <Tooltip title="Ver histórico">
                    <IconButton
                      size="small"
                      onClick={() => onAcao('historico', f)}
                      aria-label={`Ver histórico do fornecedor ${f.nome}`}
                    >
                      <HistoryIcon fontSize="small" />
                    </IconButton>
                  </Tooltip>
                </SePermitido>
                <SePermitido qualquer={['FORNECEDOR_EDITAR']}>
                  <Tooltip title="Editar">
                    <IconButton
                      size="small"
                      onClick={() => onAcao('editar', f)}
                      aria-label={`Editar fornecedor ${f.nome}`}
                    >
                      <EditIcon fontSize="small" />
                    </IconButton>
                  </Tooltip>
                </SePermitido>
                <SePermitido qualquer={['FORNECEDOR_DESATIVAR']}>
                  <Tooltip title={f.ativo ? 'Desativar' : 'Reativar'}>
                    <IconButton
                      size="small"
                      onClick={() => onAcao('situacao', f)}
                      aria-label={`${f.ativo ? 'Desativar' : 'Reativar'} fornecedor ${f.nome}`}
                    >
                      {f.ativo ? <BlockIcon fontSize="small" /> : <ReativarIcon fontSize="small" />}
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
