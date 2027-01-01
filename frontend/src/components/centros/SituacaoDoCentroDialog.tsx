import Alert from '@mui/material/Alert'
import Button from '@mui/material/Button'
import Dialog from '@mui/material/Dialog'
import DialogActions from '@mui/material/DialogActions'
import DialogContent from '@mui/material/DialogContent'
import DialogContentText from '@mui/material/DialogContentText'
import DialogTitle from '@mui/material/DialogTitle'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { desativarCentro, invalidarCentros, reativarCentro } from '../../api/centrosDeTrabalho'
import type { CentroDeTrabalho } from '../../types'
import { mensagemDeErroDaApi } from '../../utils/mensagensDeErro'

const DESATIVAR = {
  verbo: 'Desativar',
  enviando: 'Desativando…',
  executar: desativarCentro,
  consequencia:
    'Ele deixa de aparecer ao criar ordens. As ordens que já o usam continuam como estão e podem ser concluídas. Você pode reativá-lo depois.',
}
const REATIVAR = {
  verbo: 'Reativar',
  enviando: 'Reativando…',
  executar: reativarCentro,
  consequencia: 'Ele volta a aparecer ao criar ordens.',
}

interface SituacaoDoCentroDialogProps {
  centro: CentroDeTrabalho
  onFechar: () => void
}

/** Confirma a desativação de um centro ativo ou a reativação de um inativo. Monte só enquanto estiver aberto. */
export function SituacaoDoCentroDialog({ centro, onFechar }: SituacaoDoCentroDialogProps) {
  const queryClient = useQueryClient()
  const acao = centro.ativo ? DESATIVAR : REATIVAR

  const { mutate, isPending, error } = useMutation({
    mutationFn: () => acao.executar(centro.id),
    onSuccess: onFechar,
    onSettled: () => {
      invalidarCentros(queryClient)
    },
  })

  return (
    <Dialog
      open
      onClose={isPending ? undefined : onFechar}
      fullWidth
      maxWidth="xs"
      aria-labelledby="titulo-situacao-centro"
    >
      <DialogTitle id="titulo-situacao-centro" sx={{ overflowWrap: 'anywhere' }}>
        {acao.verbo} o centro {centro.nome}?
      </DialogTitle>
      <DialogContent>
        {error && (
          <Alert severity="error" sx={{ mb: 2 }}>
            {mensagemDeErroDaApi(error, 'Não foi possível mudar a situação do centro. Tente novamente.')}
          </Alert>
        )}
        <DialogContentText>{acao.consequencia}</DialogContentText>
      </DialogContent>
      <DialogActions sx={{ px: 3, pb: 2 }}>
        <Button onClick={onFechar} disabled={isPending}>
          Cancelar
        </Button>
        <Button
          color={centro.ativo ? 'warning' : 'primary'}
          variant="contained"
          onClick={() => mutate()}
          disabled={isPending}
        >
          {isPending ? acao.enviando : acao.verbo}
        </Button>
      </DialogActions>
    </Dialog>
  )
}
