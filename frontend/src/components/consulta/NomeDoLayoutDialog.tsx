import { useState, type FormEvent } from 'react'
import Alert from '@mui/material/Alert'
import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import Dialog from '@mui/material/Dialog'
import DialogActions from '@mui/material/DialogActions'
import DialogContent from '@mui/material/DialogContent'
import DialogTitle from '@mui/material/DialogTitle'
import Stack from '@mui/material/Stack'
import TextField from '@mui/material/TextField'

const TAMANHO_MAXIMO_DO_NOME = 60

interface NomeDoLayoutDialogProps {
  titulo: string
  nomeInicial: string
  salvando: boolean
  erro: string | null
  onSalvar: (nome: string) => void
  onFechar: () => void
}

/** Pede o nome do layout, ao salvar um novo ou renomear. Monte só enquanto estiver aberto. */
export function NomeDoLayoutDialog({
  titulo,
  nomeInicial,
  salvando,
  erro,
  onSalvar,
  onFechar,
}: NomeDoLayoutDialogProps) {
  const [texto, setTexto] = useState(nomeInicial)
  const [faltando, setFaltando] = useState(false)

  const enviar = (evento: FormEvent) => {
    evento.preventDefault()
    const nome = texto.trim()
    if (salvando) return
    if (!nome) {
      setFaltando(true)
      return
    }
    if (nome === nomeInicial) {
      onFechar()
      return
    }
    onSalvar(nome)
  }

  return (
    <Dialog
      open
      onClose={salvando ? undefined : onFechar}
      fullWidth
      maxWidth="xs"
      aria-labelledby="titulo-nome-do-layout"
    >
      <DialogTitle id="titulo-nome-do-layout">{titulo}</DialogTitle>
      <Box component="form" onSubmit={enviar} noValidate sx={{ display: 'contents' }}>
        <DialogContent dividers>
          <Stack spacing={2}>
            {erro && (
              <Alert severity="error" sx={{ overflowWrap: 'anywhere' }}>
                {erro}
              </Alert>
            )}
            <TextField
              label="Nome *"
              value={texto}
              onChange={(e) => {
                setTexto(e.target.value)
                setFaltando(false)
              }}
              fullWidth
              autoFocus
              placeholder="Ex.: Reunião semanal"
              error={faltando}
              helperText={faltando ? 'Informe o nome do layout.' : 'Só você vê os seus layouts.'}
              slotProps={{
                htmlInput: { maxLength: TAMANHO_MAXIMO_DO_NOME, autoComplete: 'off', 'aria-required': true },
              }}
            />
          </Stack>
        </DialogContent>
        <DialogActions sx={{ px: 3, py: 2 }}>
          <Button onClick={onFechar} disabled={salvando}>
            Cancelar
          </Button>
          <Button type="submit" variant="contained" disabled={salvando}>
            {salvando ? 'Salvando…' : 'Salvar'}
          </Button>
        </DialogActions>
      </Box>
    </Dialog>
  )
}
