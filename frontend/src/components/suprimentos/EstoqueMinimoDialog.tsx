import { useState, type FormEvent } from 'react'
import Alert from '@mui/material/Alert'
import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import Dialog from '@mui/material/Dialog'
import DialogActions from '@mui/material/DialogActions'
import DialogContent from '@mui/material/DialogContent'
import DialogContentText from '@mui/material/DialogContentText'
import DialogTitle from '@mui/material/DialogTitle'
import InputAdornment from '@mui/material/InputAdornment'
import Stack from '@mui/material/Stack'
import TextField from '@mui/material/TextField'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { consultarEstoqueDoMaterial, invalidarEstoqueMinimo } from '../../api/estoque'
import { definirEstoqueMinimo } from '../../api/materiais'
import type { PosicaoEstoque } from '../../types'
import { ehEdicaoConcorrente, mensagemDeErroDaApi } from '../../utils/mensagensDeErro'
import { lerQuantidadeDigitada, paraDigitar } from '../../utils/quantidadeDigitada'

interface EstoqueMinimoDialogProps {
  posicao: PosicaoEstoque
  onFechar: () => void
}

/**
 * Define, muda ou remove o mínimo de um material. Monte só enquanto estiver aberto: guarda o material como estava ao
 * abrir, e o servidor recusa (409) se outra pessoa o alterou depois (ADR-0034).
 */
export function EstoqueMinimoDialog({ posicao, onFechar }: EstoqueMinimoDialogProps) {
  const [lida, setLida] = useState(posicao)
  const [texto, setTexto] = useState(() => paraDigitar(posicao.estoqueMinimo))
  const [erroDoCampo, setErroDoCampo] = useState<string | null>(null)
  const [erro, setErro] = useState<string | null>(null)
  const [conflito, setConflito] = useState(false)
  const queryClient = useQueryClient()
  const temMinimo = lida.estoqueMinimo !== null

  const { mutate: salvar, isPending: salvando } = useMutation({
    mutationFn: (quantidade: number | null) =>
      definirEstoqueMinimo(lida.materialId, { quantidade, versao: lida.versaoDoMaterial }),
    onSuccess: onFechar,
    onError: (err: unknown) => {
      setConflito(ehEdicaoConcorrente(err))
      setErro(mensagemDeErroDaApi(err, 'Não foi possível salvar o estoque mínimo. Tente novamente.'))
    },
    // Na recusa também: ela costuma vir de mudança feita por outra pessoa.
    onSettled: () => {
      invalidarEstoqueMinimo(queryClient)
    },
  })

  /** Vem da consulta do estoque, e não do material: quem define o mínimo pode não ter acesso ao cadastro. */
  const { mutate: carregarValorAtual, isPending: recarregando } = useMutation({
    mutationFn: () => consultarEstoqueDoMaterial(lida.materialId),
    onSuccess: (atual) => {
      setLida(atual)
      setTexto(paraDigitar(atual.estoqueMinimo))
      setErroDoCampo(null)
      setErro(null)
      setConflito(false)
    },
    onError: (err: unknown) => {
      setErro(mensagemDeErroDaApi(err, 'Não foi possível carregar o valor atual. Tente novamente.'))
    },
  })
  const bloqueado = salvando || recarregando || conflito

  const alterar = (valor: string) => {
    // O aviso de conflito fica até recarregar: sem isso, digitar esconderia a única saída.
    if (!conflito) setErro(null)
    setErroDoCampo(null)
    setTexto(valor)
  }

  const enviar = (evento: FormEvent) => {
    evento.preventDefault()
    if (bloqueado) return
    const lido = lerQuantidadeDigitada(texto)
    if ('erro' in lido) {
      setErroDoCampo(lido.erro)
      return
    }
    if (lido.valor === lida.estoqueMinimo) {
      onFechar()
      return
    }
    salvar(lido.valor)
  }

  return (
    <Dialog
      open
      onClose={salvando ? undefined : onFechar}
      fullWidth
      maxWidth="xs"
      aria-labelledby="titulo-estoque-minimo"
    >
      <DialogTitle id="titulo-estoque-minimo">
        {posicao.estoqueMinimo === null ? 'Definir estoque mínimo' : 'Alterar estoque mínimo'}
      </DialogTitle>
      <Box component="form" onSubmit={enviar} noValidate sx={{ display: 'contents' }}>
        <DialogContent dividers>
          <Stack spacing={2}>
            {erro && (
              // O botão desce para a linha de baixo, em vez de espremer a mensagem.
              <Alert
                severity={conflito ? 'warning' : 'error'}
                sx={{ flexWrap: 'wrap', '& .MuiAlert-message': { flex: '1 1 240px' } }}
                action={
                  conflito ? (
                    <Button
                      color="inherit"
                      size="small"
                      sx={{ whiteSpace: 'nowrap' }}
                      onClick={() => carregarValorAtual()}
                      disabled={recarregando}
                    >
                      {recarregando ? 'Carregando…' : 'Carregar valor atual'}
                    </Button>
                  ) : undefined
                }
              >
                {erro}
              </Alert>
            )}
            <DialogContentText variant="body2" sx={{ overflowWrap: 'anywhere' }}>
              {posicao.descricao}. O estoque avisa quando o saldo disponível fica menor que o mínimo. Ordens e consumos
              não são bloqueados.
            </DialogContentText>
            <TextField
              label="Estoque mínimo *"
              value={texto}
              onChange={(e) => alterar(e.target.value)}
              fullWidth
              autoFocus
              error={erroDoCampo !== null}
              helperText={erroDoCampo ?? 'Ex.: 1500 ou 1500,5'}
              slotProps={{
                input: { endAdornment: <InputAdornment position="end">{posicao.unidadeDeMedida}</InputAdornment> },
                htmlInput: { inputMode: 'decimal', autoComplete: 'off', 'aria-required': true },
              }}
            />
          </Stack>
        </DialogContent>
        <DialogActions sx={{ px: 3, py: 2, flexWrap: 'wrap', rowGap: 1 }}>
          {temMinimo && (
            <Button color="warning" onClick={() => salvar(null)} disabled={bloqueado} sx={{ mr: 'auto' }}>
              Remover mínimo
            </Button>
          )}
          <Button onClick={onFechar} disabled={salvando}>
            Cancelar
          </Button>
          <Button type="submit" variant="contained" disabled={bloqueado}>
            {salvando ? 'Salvando…' : 'Salvar'}
          </Button>
        </DialogActions>
      </Box>
    </Dialog>
  )
}
