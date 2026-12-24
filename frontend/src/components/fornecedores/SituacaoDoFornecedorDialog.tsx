import Alert from '@mui/material/Alert'
import Button from '@mui/material/Button'
import Dialog from '@mui/material/Dialog'
import DialogActions from '@mui/material/DialogActions'
import DialogContent from '@mui/material/DialogContent'
import DialogContentText from '@mui/material/DialogContentText'
import DialogTitle from '@mui/material/DialogTitle'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { desativarFornecedor, invalidarFornecedores, reativarFornecedor } from '../../api/fornecedores'
import type { Fornecedor } from '../../types'
import { mensagemDeErroDaApi } from '../../utils/mensagensDeErro'

const DESATIVAR = {
  verbo: 'Desativar',
  enviando: 'Desativando…',
  executar: desativarFornecedor,
  consequencia:
    'Ele deixa de ser aceito em notas novas. As notas e os lotes dele continuam como estão, e o saldo pode ser consumido. Você pode reativá-lo depois.',
}
const REATIVAR = {
  verbo: 'Reativar',
  enviando: 'Reativando…',
  executar: reativarFornecedor,
  consequencia: 'Ele volta a ser aceito em notas novas.',
}

interface SituacaoDoFornecedorDialogProps {
  fornecedor: Fornecedor
  onFechar: () => void
}

/** Confirma a desativação de um fornecedor ativo ou a reativação de um inativo. Monte só enquanto estiver aberto. */
export function SituacaoDoFornecedorDialog({ fornecedor, onFechar }: SituacaoDoFornecedorDialogProps) {
  const queryClient = useQueryClient()
  const acao = fornecedor.ativo ? DESATIVAR : REATIVAR

  const { mutate, isPending, error } = useMutation({
    mutationFn: () => acao.executar(fornecedor.id),
    onSuccess: onFechar,
    onSettled: () => {
      invalidarFornecedores(queryClient)
    },
  })

  return (
    <Dialog
      open
      onClose={isPending ? undefined : onFechar}
      fullWidth
      maxWidth="xs"
      aria-labelledby="titulo-situacao-fornecedor"
    >
      <DialogTitle id="titulo-situacao-fornecedor" sx={{ overflowWrap: 'anywhere' }}>
        {acao.verbo} o fornecedor {fornecedor.nome}?
      </DialogTitle>
      <DialogContent>
        {error && (
          <Alert severity="error" sx={{ mb: 2 }}>
            {mensagemDeErroDaApi(error, 'Não foi possível mudar a situação do fornecedor. Tente novamente.')}
          </Alert>
        )}
        <DialogContentText>{acao.consequencia}</DialogContentText>
      </DialogContent>
      <DialogActions sx={{ px: 3, pb: 2 }}>
        <Button onClick={onFechar} disabled={isPending}>
          Cancelar
        </Button>
        <Button
          color={fornecedor.ativo ? 'warning' : 'primary'}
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
