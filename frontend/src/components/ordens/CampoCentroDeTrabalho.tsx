import MenuItem from '@mui/material/MenuItem'
import TextField from '@mui/material/TextField'
import { useQuery } from '@tanstack/react-query'
import { pesquisarCentros } from '../../api/centrosDeTrabalho'

/** Teto de uma página na API; são dezenas de centros, não centenas. */
const MAXIMO_DE_CENTROS = 100

interface CampoCentroDeTrabalhoProps {
  valor: string
  onChange: (centro: string) => void
  /** Centro que a ordem já tem: segue disponível mesmo inativo, porque o servidor aceita mantê-lo (ADR-0043). */
  atual?: string
  /** Falso enquanto o diálogo está fechado: não consulta o servidor. */
  habilitado?: boolean
}

/** Escolha do centro da ordem entre os ativos do cadastro. */
export function CampoCentroDeTrabalho({ valor, onChange, atual, habilitado = true }: CampoCentroDeTrabalhoProps) {
  const { data, isError } = useQuery({
    queryKey: ['centros-de-trabalho', 'ativos'],
    queryFn: () => pesquisarCentros({ ativo: true, tamanho: MAXIMO_DE_CENTROS }),
    enabled: habilitado,
  })
  const ativos = data?.itens.map((c) => c.nome) ?? []
  const incompleta = data !== undefined && data.total > ativos.length
  // O escolhido também fica: se alguém o desativa com a tela aberta, ele não some do campo sem explicação.
  const foraDaLista = [...new Set([atual, valor])].filter((nome): nome is string => !!nome && !ativos.includes(nome))
  const sabeQueEstaInativo = data !== undefined && !incompleta

  const ajuda = () => {
    if (isError)
      return 'Não foi possível carregar os centros de trabalho. Feche e abra esta janela para tentar de novo.'
    if (!data) return 'Carregando centros de trabalho…'
    if (ativos.length === 0)
      return 'Nenhum centro de trabalho ativo. Cadastre ou reative um em Cadastros › Centros de trabalho.'
    if (incompleta) return `Há ${data.total} centros ativos, e só os ${ativos.length} primeiros aparecem aqui.`
    return undefined
  }

  return (
    <TextField
      select
      label="Centro de trabalho *"
      value={valor}
      onChange={(e) => onChange(e.target.value)}
      fullWidth
      disabled={ativos.length === 0 && foraDaLista.length === 0}
      error={isError}
      helperText={ajuda()}
      // O motivo do bloqueio precisa ser legível; o padrão o apaga junto com o campo.
      slotProps={{ formHelperText: { sx: { '&.Mui-disabled:not(.Mui-error)': { color: 'text.secondary' } } } }}
    >
      {foraDaLista.map((nome) => (
        <MenuItem key={nome} value={nome}>
          {nome}
          {sabeQueEstaInativo ? ' (inativo)' : ''}
        </MenuItem>
      ))}
      {ativos.map((nome) => (
        <MenuItem key={nome} value={nome}>
          {nome}
        </MenuItem>
      ))}
    </TextField>
  )
}
