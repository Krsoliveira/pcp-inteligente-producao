import type { ReactNode } from 'react'
import { flushSync } from 'react-dom'
import Alert from '@mui/material/Alert'
import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import Checkbox from '@mui/material/Checkbox'
import Dialog from '@mui/material/Dialog'
import DialogActions from '@mui/material/DialogActions'
import DialogContent from '@mui/material/DialogContent'
import DialogTitle from '@mui/material/DialogTitle'
import FormControl from '@mui/material/FormControl'
import FormControlLabel from '@mui/material/FormControlLabel'
import FormHelperText from '@mui/material/FormHelperText'
import FormLabel from '@mui/material/FormLabel'
import IconButton from '@mui/material/IconButton'
import Radio from '@mui/material/Radio'
import RadioGroup from '@mui/material/RadioGroup'
import Stack from '@mui/material/Stack'
import ArrowDownwardIcon from '@mui/icons-material/ArrowDownward'
import ArrowUpwardIcon from '@mui/icons-material/ArrowUpward'
import type { EscolhaDeColuna } from '../../utils/layoutDeColunas'
import type { Orientacao } from '../../utils/pdf'

interface JanelaDePdfProps {
  /** A escolha do layout salvo, acima das colunas. */
  layouts: ReactNode
  colunas: EscolhaDeColuna[]
  onColunas: (colunas: EscolhaDeColuna[]) => void
  orientacao: Orientacao
  onOrientacao: (orientacao: Orientacao) => void
  gerando: boolean
  /** Texto do botão enquanto gera. */
  andamento: string
  erro: string | null
  onGerar: () => void
  onFechar: () => void
}

type Sentido = 'subir' | 'descer'

const idDoBotao = (chave: string, sentido: Sentido) => `pdf-${sentido}-${chave}`

/** Escolhe as colunas do PDF, a ordem delas e a orientação da página. */
export function JanelaDePdf({
  layouts,
  colunas,
  onColunas,
  orientacao,
  onOrientacao,
  gerando,
  andamento,
  erro,
  onGerar,
  onFechar,
}: JanelaDePdfProps) {
  const marcadas = colunas.filter((c) => c.marcada).length
  const marcar = (chave: string, marcada: boolean) =>
    onColunas(colunas.map((c) => (c.chave === chave ? { ...c, marcada } : c)))

  const mover = (posicao: number, sentido: Sentido) => {
    const destino = sentido === 'subir' ? posicao - 1 : posicao + 1
    if (destino < 0 || destino >= colunas.length) return
    const novas = [...colunas]
    const [coluna] = novas.splice(posicao, 1)
    novas.splice(destino, 0, coluna)
    // Mudar o botão de lugar na página tira o foco dele: sem devolver, quem usa teclado recomeçaria a cada passo.
    flushSync(() => onColunas(novas))
    document.getElementById(idDoBotao(coluna.chave, sentido))?.focus()
  }

  return (
    <Dialog open onClose={gerando ? undefined : onFechar} fullWidth maxWidth="xs" aria-labelledby="titulo-pdf">
      <DialogTitle id="titulo-pdf">Exportar PDF</DialogTitle>
      <DialogContent dividers>
        <Stack spacing={2}>
          {erro && <Alert severity="error">{erro}</Alert>}
          {layouts}
          <FormControl component="fieldset" disabled={gerando} error={marcadas === 0}>
            <FormLabel component="legend">Colunas, na ordem em que aparecem</FormLabel>
            <FormControlLabel
              label="Todas as colunas"
              control={
                <Checkbox
                  size="small"
                  checked={marcadas === colunas.length}
                  indeterminate={marcadas > 0 && marcadas < colunas.length}
                  onChange={(e) => onColunas(colunas.map((c) => ({ ...c, marcada: e.target.checked })))}
                />
              }
            />
            <Box
              component="ol"
              aria-label="Colunas do PDF"
              sx={{ listStyle: 'none', m: 0, p: 0, borderTop: '1px solid', borderColor: 'divider' }}
            >
              {colunas.map(({ chave, rotulo, marcada }, i) => (
                <Box component="li" key={chave} sx={{ display: 'flex', alignItems: 'center' }}>
                  <FormControlLabel
                    sx={{ flex: 1, mr: 1 }}
                    label={rotulo}
                    control={
                      <Checkbox size="small" checked={marcada} onChange={(e) => marcar(chave, e.target.checked)} />
                    }
                  />
                  {/* aria-disabled em vez de disabled: ao chegar à ponta, o botão continua com o foco. */}
                  <IconButton
                    id={idDoBotao(chave, 'subir')}
                    size="small"
                    aria-label={`Subir ${rotulo}`}
                    disabled={gerando}
                    aria-disabled={i === 0}
                    sx={{ opacity: i === 0 ? 0.3 : 1 }}
                    onClick={() => mover(i, 'subir')}
                  >
                    <ArrowUpwardIcon fontSize="small" />
                  </IconButton>
                  <IconButton
                    id={idDoBotao(chave, 'descer')}
                    size="small"
                    aria-label={`Descer ${rotulo}`}
                    disabled={gerando}
                    aria-disabled={i === colunas.length - 1}
                    sx={{ opacity: i === colunas.length - 1 ? 0.3 : 1 }}
                    onClick={() => mover(i, 'descer')}
                  >
                    <ArrowDownwardIcon fontSize="small" />
                  </IconButton>
                </Box>
              ))}
            </Box>
            {marcadas === 0 && (
              <FormHelperText role="alert" sx={{ mx: 0 }}>
                Marque ao menos uma coluna.
              </FormHelperText>
            )}
          </FormControl>
          <FormControl disabled={gerando}>
            <FormLabel id="pdf-orientacao">Página (A4)</FormLabel>
            <RadioGroup
              row
              aria-labelledby="pdf-orientacao"
              value={orientacao}
              onChange={(e) => onOrientacao(e.target.value as Orientacao)}
            >
              <FormControlLabel value="PAISAGEM" control={<Radio size="small" />} label="Paisagem" />
              <FormControlLabel value="RETRATO" control={<Radio size="small" />} label="Retrato" />
            </RadioGroup>
          </FormControl>
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button onClick={onFechar} disabled={gerando}>
          Cancelar
        </Button>
        <Button variant="contained" onClick={onGerar} disabled={gerando || marcadas === 0}>
          {gerando ? andamento : 'Gerar PDF'}
        </Button>
      </DialogActions>
    </Dialog>
  )
}
