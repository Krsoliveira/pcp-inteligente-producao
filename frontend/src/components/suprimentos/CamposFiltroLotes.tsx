import FormControlLabel from '@mui/material/FormControlLabel'
import InputAdornment from '@mui/material/InputAdornment'
import MenuItem from '@mui/material/MenuItem'
import Switch from '@mui/material/Switch'
import TextField from '@mui/material/TextField'
import SearchIcon from '@mui/icons-material/Search'
import { STATUS_DE_LOTE_VALIDOS, rotuloDoStatusDeLote } from '../StatusBadge'
import type { StatusLote } from '../../types'

interface CamposFiltroLotesProps {
  busca: string
  onBusca: (valor: string) => void
  status: StatusLote | 'TODOS'
  onStatus: (valor: StatusLote | 'TODOS') => void
  vencendo: boolean
  onVencendo: (valor: boolean) => void
}

export function CamposFiltroLotes({ busca, onBusca, status, onStatus, vencendo, onVencendo }: CamposFiltroLotesProps) {
  return (
    <>
      <TextField
        label="Lote, nota fiscal ou fornecedor"
        value={busca}
        onChange={(e) => onBusca(e.target.value)}
        sx={{ flex: 1, minWidth: 260 }}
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
        onChange={(e) => onStatus(e.target.value as StatusLote | 'TODOS')}
        sx={{ minWidth: 180 }}
      >
        <MenuItem value="TODOS">Todos os status</MenuItem>
        {STATUS_DE_LOTE_VALIDOS.map((s) => (
          <MenuItem key={s} value={s}>
            {rotuloDoStatusDeLote(s)}
          </MenuItem>
        ))}
      </TextField>
      <FormControlLabel
        control={<Switch checked={vencendo} onChange={(e) => onVencendo(e.target.checked)} />}
        label="Vencendo em até 30 dias"
        sx={{ alignSelf: 'center' }}
      />
    </>
  )
}
