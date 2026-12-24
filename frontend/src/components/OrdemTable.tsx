import { Link as RouterLink, useNavigate } from 'react-router-dom'
import { usePermissoes } from '../hooks/usePermissoes'
import Table from '@mui/material/Table'
import TableBody from '@mui/material/TableBody'
import TableCell from '@mui/material/TableCell'
import TableContainer from '@mui/material/TableContainer'
import TableHead from '@mui/material/TableHead'
import TableRow from '@mui/material/TableRow'
import IconButton from '@mui/material/IconButton'
import Tooltip from '@mui/material/Tooltip'
import Box from '@mui/material/Box'
import Typography from '@mui/material/Typography'
import PlaylistAddOutlinedIcon from '@mui/icons-material/PlaylistAddOutlined'
import SwapHorizIcon from '@mui/icons-material/SwapHoriz'
import WarningAmberIcon from '@mui/icons-material/WarningAmber'
import OpenInNewIcon from '@mui/icons-material/OpenInNew'
import ListAltIcon from '@mui/icons-material/ListAlt'
import { StatusOrdemBadge, rotuloDoStatusDeOrdem } from './StatusBadge'
import { LinkDaLinha } from './consulta/LinkDaLinha'
import { CelulaDeCabecalho, type Coluna, type ControleDaTabela } from './consulta/TabelaInterativa'

import { EmptyState } from './EmptyState'
import { formatarData, formatarQuantidade } from '../utils/formatacao'
import type { OrdemProducao } from '../types'

interface OrdemTableProps {
  ordens: OrdemProducao[]
  onAtualizarStatus: (ordem: OrdemProducao) => void
  /** Quando informado, o cabeçalho ordena e filtra por coluna (tela de resultados). */
  controle?: ControleDaTabela<OrdemProducao>
}

/** Colunas que a tela de resultados ordena e filtra; o texto é o que aparece na célula. */
const SO_PARA_LEITOR_DE_TELA = {
  position: 'absolute',
  width: '1px',
  height: '1px',
  overflow: 'hidden',
  clipPath: 'inset(50%)',
  whiteSpace: 'nowrap',
}

export const colunasDeOrdens: Coluna<OrdemProducao>[] = [
  { chave: 'codigo', rotulo: 'Código', valor: (o) => o.codigo },
  { chave: 'centro', rotulo: 'Centro de trabalho', valor: (o) => o.centroDeTrabalho },
  { chave: 'quantidade', rotulo: 'Qtd', valor: (o) => o.quantidade, texto: (o) => formatarQuantidade(o.quantidade) },
  { chave: 'inicio', rotulo: 'Início', valor: (o) => o.inicioPlanejado, texto: (o) => formatarData(o.inicioPlanejado) },
  { chave: 'fim', rotulo: 'Fim', valor: (o) => o.fimPlanejado, texto: (o) => formatarData(o.fimPlanejado) },
  { chave: 'status', rotulo: 'Status', valor: (o) => rotuloDoStatusDeOrdem(o.status) },
]

export function OrdemTable({ ordens, onAtualizarStatus, controle }: OrdemTableProps) {
  const navigate = useNavigate()
  const { tem } = usePermissoes()

  if (ordens.length === 0) {
    return (
      <EmptyState
        Icone={ListAltIcon}
        titulo="Nenhuma ordem encontrada"
        descricao="Crie uma nova ordem de produção usando o botão acima."
      />
    )
  }

  return (
    <TableContainer>
      <Table size="small">
        <TableHead sx={{ '& th': { whiteSpace: 'nowrap' } }}>
          <TableRow>
            <CelulaDeCabecalho chave="codigo" rotulo="Código" controle={controle} />
            <CelulaDeCabecalho chave="centro" rotulo="Centro de trabalho" controle={controle} />
            <CelulaDeCabecalho chave="quantidade" rotulo="Qtd" controle={controle} align="right" />
            <CelulaDeCabecalho chave="inicio" rotulo="Início" controle={controle} />
            <CelulaDeCabecalho chave="fim" rotulo="Fim" controle={controle} />
            <CelulaDeCabecalho chave="status" rotulo="Status" controle={controle} />
            <TableCell align="center" sx={{ width: 40, position: 'relative' }}>
              <Box component="span" sx={SO_PARA_LEITOR_DE_TELA}>
                Atraso
              </Box>
            </TableCell>
            <TableCell align="right" sx={{ width: 80 }}>
              Ações
            </TableCell>
          </TableRow>
        </TableHead>
        <TableBody>
          {ordens.map((ordem) => (
            <TableRow key={ordem.id} hover onClick={() => navigate(`/ordens/${ordem.id}`)} sx={{ cursor: 'pointer' }}>
              <TableCell>
                <LinkDaLinha para={`/ordens/${ordem.id}`}>{ordem.codigo}</LinkDaLinha>
              </TableCell>
              <TableCell>
                <Typography variant="body2">{ordem.centroDeTrabalho}</Typography>
              </TableCell>
              <TableCell align="right">
                <Typography variant="body2">{formatarQuantidade(ordem.quantidade)}</Typography>
              </TableCell>
              <TableCell>
                <Typography variant="body2" noWrap sx={{ color: 'text.secondary' }}>
                  {formatarData(ordem.inicioPlanejado)}
                </Typography>
              </TableCell>
              <TableCell>
                <Typography variant="body2" noWrap sx={{ color: 'text.secondary' }}>
                  {formatarData(ordem.fimPlanejado)}
                </Typography>
              </TableCell>
              <TableCell>
                <StatusOrdemBadge status={ordem.status} />
              </TableCell>
              <TableCell align="center">
                {ordem.atrasada && (
                  <Tooltip title="Ordem atrasada">
                    <WarningAmberIcon color="error" sx={{ fontSize: 16 }} />
                  </Tooltip>
                )}
              </TableCell>
              <TableCell align="right" onClick={(e) => e.stopPropagation()}>
                <Box sx={{ display: 'flex', gap: 0.5, justifyContent: 'flex-end' }}>
                  {ordem.status === 'EM_PRODUCAO' && tem('CONSUMO_REGISTRAR') && (
                    <Tooltip title="Lançar consumo">
                      <IconButton
                        size="small"
                        color="primary"
                        component={RouterLink}
                        to={`/ordens/${ordem.id}/lancar-consumo`}
                        aria-label={`Lançar consumo da ordem ${ordem.codigo}`}
                      >
                        <PlaylistAddOutlinedIcon sx={{ fontSize: 16 }} />
                      </IconButton>
                    </Tooltip>
                  )}
                  {!['CONCLUIDA', 'CANCELADA'].includes(ordem.status) && tem('ORDEM_ATUALIZAR_STATUS') && (
                    <Tooltip title="Atualizar status">
                      <IconButton
                        size="small"
                        onClick={(e) => {
                          e.stopPropagation()
                          onAtualizarStatus(ordem)
                        }}
                        color="primary"
                        aria-label={`Atualizar status da ordem ${ordem.codigo}`}
                      >
                        <SwapHorizIcon sx={{ fontSize: 16 }} />
                      </IconButton>
                    </Tooltip>
                  )}
                  <Tooltip title="Ver detalhes">
                    <IconButton
                      size="small"
                      onClick={() => navigate(`/ordens/${ordem.id}`)}
                      color="default"
                      aria-label={`Ver detalhes da ordem ${ordem.codigo}`}
                    >
                      <OpenInNewIcon sx={{ fontSize: 16 }} />
                    </IconButton>
                  </Tooltip>
                </Box>
              </TableCell>
            </TableRow>
          ))}
        </TableBody>
      </Table>
    </TableContainer>
  )
}
