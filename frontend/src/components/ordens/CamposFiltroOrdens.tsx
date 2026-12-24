import InputAdornment from '@mui/material/InputAdornment'
import MenuItem from '@mui/material/MenuItem'
import TextField from '@mui/material/TextField'
import SearchIcon from '@mui/icons-material/Search'
import type { StatusOrdem } from '../../types'
import { CamposDePeriodo } from '../consulta/CamposDePeriodo'
import { rotuloDoStatusDeOrdem } from '../StatusBadge'

const STATUS_OPCOES: Array<{ label: string; value: StatusOrdem | 'TODAS' }> = [
  { label: 'Todos os status', value: 'TODAS' },
  ...(['PLANEJADA', 'LIBERADA', 'EM_PRODUCAO', 'CONCLUIDA', 'CANCELADA'] as const).map((value) => ({
    label: rotuloDoStatusDeOrdem(value),
    value,
  })),
]

/** Status aceitos na URL; qualquer outro valor é ignorado. */
export const STATUS_VALIDOS = STATUS_OPCOES.map((o) => o.value).filter((v): v is StatusOrdem => v !== 'TODAS')

interface CamposFiltroOrdensProps {
  busca: string
  onBusca: (valor: string) => void
  status: StatusOrdem | 'TODAS'
  onStatus: (valor: StatusOrdem | 'TODAS') => void
  de: string
  onDe: (valor: string) => void
  ate: string
  onAte: (valor: string) => void
}

export function CamposFiltroOrdens({
  busca,
  onBusca,
  status,
  onStatus,
  de,
  onDe,
  ate,
  onAte,
}: CamposFiltroOrdensProps) {
  return (
    <>
      <TextField
        label="Código da ordem"
        placeholder="Ex.: OP-2026-04"
        value={busca}
        onChange={(e) => onBusca(e.target.value)}
        sx={{ flex: 1, minWidth: 240 }}
        slotProps={{
          input: {
            startAdornment: (
              <InputAdornment position="start">
                <SearchIcon fontSize="small" color="action" />
              </InputAdornment>
            ),
          },
        }}
      />
      <TextField
        select
        label="Status"
        value={status}
        onChange={(e) => onStatus(e.target.value as StatusOrdem | 'TODAS')}
        sx={{ minWidth: 200 }}
      >
        {STATUS_OPCOES.map((op) => (
          <MenuItem key={op.value} value={op.value}>
            {op.label}
          </MenuItem>
        ))}
      </TextField>
      <CamposDePeriodo rotuloDe="Início de" de={de} onDe={onDe} ate={ate} onAte={onAte} />
    </>
  )
}
