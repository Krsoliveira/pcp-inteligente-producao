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
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { buscarCentro, cadastrarCentro, editarCentro, invalidarCentros } from '../../api/centrosDeTrabalho'
import type { CentroDeTrabalho } from '../../types'
import { ehEdicaoConcorrente, mensagemDeErroDaApi } from '../../utils/mensagensDeErro'

const TAMANHO_MAXIMO_DO_NOME = 60
const TAMANHO_MAXIMO_DA_DESCRICAO = 200

interface CentroDialogProps {
  /** Centro a editar; sem ele, cadastra um novo. */
  centro?: CentroDeTrabalho
  onFechar: () => void
}

const camposDe = (centro?: CentroDeTrabalho) => ({ nome: centro?.nome ?? '', descricao: centro?.descricao ?? '' })

/**
 * Cadastra ou edita um centro. Monte só enquanto estiver aberto: guarda o centro como estava ao abrir, e o servidor
 * recusa (409) se outra pessoa o alterou depois (ADR-0034).
 */
export function CentroDialog({ centro, onFechar }: CentroDialogProps) {
  const [lido, setLido] = useState(centro)
  const [campos, setCampos] = useState(() => camposDe(centro))
  const [nomeFaltando, setNomeFaltando] = useState(false)
  const [erro, setErro] = useState<string | null>(null)
  const [conflito, setConflito] = useState(false)
  const queryClient = useQueryClient()

  const nome = campos.nome.trim()
  const descricao = campos.descricao.trim()
  const mudouONome = lido !== undefined && nome !== '' && nome !== lido.nome
  const mudou = lido === undefined || mudouONome || descricao !== (lido.descricao ?? '')

  const { mutate: salvar, isPending: salvando } = useMutation({
    mutationFn: () =>
      lido ? editarCentro(lido.id, { nome, descricao, versao: lido.versao }) : cadastrarCentro({ nome, descricao }),
    onSuccess: onFechar,
    onError: (err: unknown) => {
      setConflito(ehEdicaoConcorrente(err))
      setErro(mensagemDeErroDaApi(err, 'Não foi possível salvar o centro de trabalho. Tente novamente.'))
    },
    // Na recusa também: ela costuma vir de mudança feita por outra pessoa.
    onSettled: () => {
      invalidarCentros(queryClient)
    },
  })

  /** Troca o formulário pelo centro como está agora no servidor. */
  const { mutate: carregarVersaoAtual, isPending: recarregando } = useMutation({
    mutationFn: (id: string) => buscarCentro(id),
    onSuccess: (atual) => {
      setLido(atual)
      setCampos(camposDe(atual))
      setNomeFaltando(false)
      setErro(null)
      setConflito(false)
    },
    onError: (err: unknown) => {
      setErro(mensagemDeErroDaApi(err, 'Não foi possível carregar a versão atual do centro. Tente novamente.'))
    },
  })

  const alterar = (campo: keyof typeof campos, valor: string) => {
    // O aviso de conflito fica até recarregar: sem isso, digitar esconderia a única saída.
    if (!conflito) setErro(null)
    if (campo === 'nome') setNomeFaltando(false)
    setCampos((atuais) => ({ ...atuais, [campo]: valor }))
  }

  const enviar = (evento: FormEvent) => {
    evento.preventDefault()
    if (salvando || recarregando || conflito) return
    if (!nome) {
      setNomeFaltando(true)
      return
    }
    // Sem mudança não há o que salvar: enviar deixaria um "Alterado" vazio no histórico.
    if (!mudou) {
      onFechar()
      return
    }
    salvar()
  }

  return (
    <Dialog open onClose={salvando ? undefined : onFechar} fullWidth maxWidth="xs" aria-labelledby="titulo-centro">
      <DialogTitle id="titulo-centro">{centro ? 'Editar centro de trabalho' : 'Novo centro de trabalho'}</DialogTitle>
      <Box component="form" onSubmit={enviar} noValidate sx={{ display: 'contents' }}>
        <DialogContent dividers>
          <Stack spacing={2}>
            {erro && (
              // O botão desce para a linha de baixo, em vez de espremer a mensagem.
              <Alert
                severity={conflito ? 'warning' : 'error'}
                sx={{ flexWrap: 'wrap', '& .MuiAlert-message': { flex: '1 1 240px' } }}
                action={
                  conflito && lido ? (
                    <Button
                      color="inherit"
                      size="small"
                      sx={{ whiteSpace: 'nowrap' }}
                      onClick={() => carregarVersaoAtual(lido.id)}
                      disabled={recarregando}
                    >
                      {recarregando ? 'Carregando…' : 'Carregar versão atual'}
                    </Button>
                  ) : undefined
                }
              >
                {erro}
              </Alert>
            )}
            <TextField
              label="Nome *"
              value={campos.nome}
              onChange={(e) => alterar('nome', e.target.value)}
              fullWidth
              autoFocus
              placeholder="Ex.: Montagem"
              error={nomeFaltando}
              helperText={nomeFaltando ? 'Informe o nome do centro.' : undefined}
              slotProps={{ htmlInput: { maxLength: TAMANHO_MAXIMO_DO_NOME, 'aria-required': true } }}
            />
            {mudouONome && (
              <Alert severity="info">
                O nome novo aparece em todas as ordens deste centro, inclusive as antigas. O nome anterior fica no
                histórico.
              </Alert>
            )}
            <TextField
              label="Descrição"
              value={campos.descricao}
              onChange={(e) => alterar('descricao', e.target.value)}
              fullWidth
              multiline
              rows={2}
              slotProps={{ htmlInput: { maxLength: TAMANHO_MAXIMO_DA_DESCRICAO } }}
            />
          </Stack>
        </DialogContent>
        <DialogActions sx={{ px: 3, py: 2 }}>
          <Button onClick={onFechar} disabled={salvando}>
            Cancelar
          </Button>
          <Button type="submit" variant="contained" disabled={salvando || recarregando || conflito}>
            {salvando ? 'Salvando…' : centro ? 'Salvar' : 'Cadastrar'}
          </Button>
        </DialogActions>
      </Box>
    </Dialog>
  )
}
