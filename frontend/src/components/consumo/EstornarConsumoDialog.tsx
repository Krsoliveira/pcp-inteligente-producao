import { useState, type FormEvent } from 'react'
import Alert from '@mui/material/Alert'
import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import Dialog from '@mui/material/Dialog'
import DialogActions from '@mui/material/DialogActions'
import DialogContent from '@mui/material/DialogContent'
import DialogContentText from '@mui/material/DialogContentText'
import DialogTitle from '@mui/material/DialogTitle'
import Skeleton from '@mui/material/Skeleton'
import Table from '@mui/material/Table'
import TableBody from '@mui/material/TableBody'
import TableCell from '@mui/material/TableCell'
import TableHead from '@mui/material/TableHead'
import TableRow from '@mui/material/TableRow'
import TextField from '@mui/material/TextField'
import Typography from '@mui/material/Typography'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { estornarConsumo, listarLotesDoConsumo } from '../../api/consumos'
import { invalidarDadosDaOrdem } from '../../api/invalidacao'
import type { ConsumoMaterial } from '../../types'
import { formatarQuantidade } from '../../utils/formatacao'
import { mensagemDeErroAoCarregar, mensagemDeErroDaApi } from '../../utils/mensagensDeErro'
import { StatusLoteBadge } from '../StatusBadge'

/** Mesmo limite do servidor (RN-07). */
const MOTIVO_MAXIMO = 500

interface EstornarConsumoDialogProps {
  consumo: ConsumoMaterial
  /** Como o material aparece para o usuário, ex.: "110.000.001 Aço". */
  nomeDoMaterial: string
  ordemId: string
  onFechar: () => void
}

/**
 * Confirma o estorno de um consumo (ADR-0041): mostra o que volta a cada lote e pede o motivo.
 * Monte só enquanto estiver aberto: cada abertura começa com o motivo em branco.
 */
export function EstornarConsumoDialog({ consumo, nomeDoMaterial, ordemId, onFechar }: EstornarConsumoDialogProps) {
  const [motivo, setMotivo] = useState('')
  const [erroDoMotivo, setErroDoMotivo] = useState<string | null>(null)
  const queryClient = useQueryClient()

  // Sem cache: quem confirma precisa ver os lotes de agora, não os de um lançamento já estornado.
  const lotesQuery = useQuery({
    queryKey: ['lotes-do-consumo', consumo.id],
    queryFn: () => listarLotesDoConsumo(ordemId, consumo.id),
    staleTime: 0,
    gcTime: 0,
  })

  const { mutate, isPending, error } = useMutation({
    mutationFn: (texto: string) => estornarConsumo(ordemId, consumo.id, texto),
    onSuccess: onFechar,
    // Na recusa também: ela costuma vir de mudança feita por outra pessoa.
    onSettled: () => {
      invalidarDadosDaOrdem(queryClient, ordemId)
    },
  })

  const estornar = (evento: FormEvent) => {
    evento.preventDefault()
    if (isPending || !lotesQuery.isSuccess) return
    if (!motivo.trim()) {
      setErroDoMotivo('Informe o motivo do estorno.')
      return
    }
    mutate(motivo.trim())
  }

  return (
    <Dialog open onClose={isPending ? undefined : onFechar} fullWidth maxWidth="sm" aria-labelledby="titulo-estorno">
      <DialogTitle id="titulo-estorno">Estornar o consumo de {nomeDoMaterial}?</DialogTitle>
      <Box component="form" onSubmit={estornar} noValidate sx={{ display: 'contents' }}>
        <DialogContent dividers>
          {error && (
            <Alert severity="error" sx={{ mb: 2 }}>
              {mensagemDeErroDaApi(error, 'Não foi possível estornar o consumo. Tente novamente.')}
            </Alert>
          )}
          <DialogContentText sx={{ mb: 2 }}>
            O consumo de {formatarQuantidade(consumo.quantidadeConsumida, consumo.unidadeDeMedida)} será desfeito.{' '}
            {consumo.naoPlanejado
              ? 'Este item não está na lista técnica e sai da ordem; você pode adicioná-lo de novo.'
              : 'A linha volta a ficar pendente e precisa ser lançada de novo para concluir a ordem.'}
          </DialogContentText>

          {lotesQuery.isPending && (
            <Skeleton variant="rounded" height={72} role="status" aria-label="Carregando os lotes" />
          )}
          {lotesQuery.isError && (
            <Alert
              severity="error"
              action={
                <Button color="inherit" size="small" onClick={() => lotesQuery.refetch()}>
                  Tentar de novo
                </Button>
              }
            >
              {mensagemDeErroAoCarregar(lotesQuery.error, 'Não foi possível carregar os lotes deste consumo.')}
            </Alert>
          )}
          {lotesQuery.data?.length === 0 && (
            <Typography variant="body2" sx={{ color: 'text.secondary' }}>
              Nenhum lote recebe saldo: o consumo não saiu de nenhum lote.
            </Typography>
          )}
          {!!lotesQuery.data?.length && (
            <Table size="small" aria-label="Lotes que recebem o saldo">
              <TableHead>
                <TableRow>
                  <TableCell>Lote</TableCell>
                  <TableCell>Status atual</TableCell>
                  <TableCell align="right">Volta ao saldo</TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {lotesQuery.data.map((lote) => (
                  <TableRow key={lote.loteId}>
                    <TableCell sx={{ fontFamily: 'monospace', overflowWrap: 'anywhere' }}>{lote.numeroLote}</TableCell>
                    <TableCell>
                      <StatusLoteBadge status={lote.status} />
                    </TableCell>
                    <TableCell align="right">{formatarQuantidade(lote.quantidade, lote.unidadeDeMedida)}</TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          )}

          <TextField
            label="Motivo do estorno *"
            value={motivo}
            onChange={(e) => {
              setMotivo(e.target.value)
              setErroDoMotivo(null)
            }}
            error={!!erroDoMotivo}
            helperText={erroDoMotivo ?? `Fica no histórico, em seu nome. ${motivo.length}/${MOTIVO_MAXIMO}`}
            fullWidth
            multiline
            minRows={2}
            sx={{ mt: 3 }}
            slotProps={{ htmlInput: { maxLength: MOTIVO_MAXIMO, 'aria-required': true } }}
          />
        </DialogContent>
        <DialogActions sx={{ px: 3, py: 2 }}>
          <Button onClick={onFechar} disabled={isPending}>
            Cancelar
          </Button>
          <Button type="submit" color="error" variant="contained" disabled={isPending || !lotesQuery.isSuccess}>
            {isPending ? 'Estornando…' : 'Estornar consumo'}
          </Button>
        </DialogActions>
      </Box>
    </Dialog>
  )
}
