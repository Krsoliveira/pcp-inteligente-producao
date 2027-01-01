import { useState, type FormEvent } from 'react'
import Alert from '@mui/material/Alert'
import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import Dialog from '@mui/material/Dialog'
import DialogActions from '@mui/material/DialogActions'
import DialogContent from '@mui/material/DialogContent'
import DialogTitle from '@mui/material/DialogTitle'
import Grid from '@mui/material/Grid'
import InputAdornment from '@mui/material/InputAdornment'
import MenuItem from '@mui/material/MenuItem'
import TextField from '@mui/material/TextField'
import Typography from '@mui/material/Typography'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { invalidarDadosDaOrdem } from '../../api/invalidacao'
import { listarListasTecnicas } from '../../api/listasTecnicas'
import { buscarOrdemPorId, editarOrdem } from '../../api/ordens'
import type { OrdemProducao } from '../../types'
import { apenasDigitosSemZeroAEsquerda } from '../../utils/camposDaOrdem'
import { ehEdicaoConcorrente, mensagemDeErroDaApi } from '../../utils/mensagensDeErro'
import { CampoCentroDeTrabalho } from './CampoCentroDeTrabalho'
import { PreviaDoConsumo } from './PreviaDoConsumo'

interface EditarOrdemDialogProps {
  ordem: OrdemProducao
  /** Nome da versão da lista que a ordem usa, ex.: "v1"; a consulta de versões pode não trazê-la se saiu de uso. */
  versaoDaListaAtual: string | undefined
  unidadeDeMedida: string | undefined
  onFechar: () => void
}

const camposDe = (ordem: OrdemProducao) => ({
  listaTecnicaId: ordem.listaTecnicaId,
  centroDeTrabalho: ordem.centroDeTrabalho,
  quantidade: String(ordem.quantidade),
  inicioPlanejado: ordem.inicioPlanejado,
  fimPlanejado: ordem.fimPlanejado,
})

type Campos = ReturnType<typeof camposDe>

function erroDosCampos(campos: Campos): string | null {
  if (!campos.centroDeTrabalho || !campos.inicioPlanejado || !campos.fimPlanejado)
    return 'Preencha todos os campos obrigatórios.'
  if (Number(campos.quantidade) < 1) return 'Informe a quantidade (número inteiro maior que zero).'
  // Datas ISO: a ordem alfabética é a cronológica.
  if (campos.fimPlanejado < campos.inicioPlanejado) return 'O fim planejado não pode ser antes do início.'
  return null
}

/**
 * Edita uma ordem em planejamento. Monte só enquanto estiver aberto: guarda a ordem como estava ao abrir, e o servidor
 * recusa (409) se outra pessoa a alterou depois (ADR-0034).
 */
export function EditarOrdemDialog({ ordem, versaoDaListaAtual, unidadeDeMedida, onFechar }: EditarOrdemDialogProps) {
  const [lida, setLida] = useState(ordem)
  const [campos, setCampos] = useState(() => camposDe(ordem))
  const [erro, setErro] = useState<string | null>(null)
  const [conflito, setConflito] = useState(false)
  const queryClient = useQueryClient()

  const listasQuery = useQuery({
    queryKey: ['listas-tecnicas', ordem.materialId],
    queryFn: () => listarListasTecnicas(ordem.materialId),
  })
  const listas = listasQuery.data ?? []
  const outrasVersoesEmUso = listas.filter((l) => l.status === 'ATIVA' && l.id !== lida.listaTecnicaId)
  const listaLida = listas.find((l) => l.id === lida.listaTecnicaId)
  const nomeDaListaLida =
    listaLida?.versao ?? (lida.listaTecnicaId === ordem.listaTecnicaId ? versaoDaListaAtual : undefined)
  const listaEscolhida = listas.find((l) => l.id === campos.listaTecnicaId)
  const originais = camposDe(lida)
  const mudou = (Object.keys(originais) as (keyof Campos)[]).some((campo) => campos[campo] !== originais[campo])
  const refazConsumo = campos.listaTecnicaId !== lida.listaTecnicaId || Number(campos.quantidade) !== lida.quantidade

  const { mutate: salvar, isPending: salvando } = useMutation({
    mutationFn: () => editarOrdem(ordem.id, { ...campos, quantidade: Number(campos.quantidade), versao: lida.versao }),
    onSuccess: onFechar,
    onError: (err: unknown) => {
      setConflito(ehEdicaoConcorrente(err))
      setErro(mensagemDeErroDaApi(err, 'Não foi possível salvar a ordem. Tente novamente.'))
      // A recusa pode ser de um centro desativado ou renomeado com a tela aberta: a lista precisa mostrar o atual.
      queryClient.invalidateQueries({ queryKey: ['centros-de-trabalho'] })
    },
    // Na recusa também: ela costuma vir de mudança feita por outra pessoa.
    onSettled: () => {
      invalidarDadosDaOrdem(queryClient, ordem.id)
    },
  })

  /** Troca o formulário pela ordem como está agora no servidor. */
  const { mutate: carregarVersaoAtual, isPending: recarregando } = useMutation({
    mutationFn: () => buscarOrdemPorId(ordem.id),
    onSuccess: (atual) => {
      setLida(atual)
      setCampos(camposDe(atual))
      setErro(null)
      setConflito(false)
    },
    onError: (err: unknown) => {
      setErro(mensagemDeErroDaApi(err, 'Não foi possível carregar a versão atual da ordem. Tente novamente.'))
    },
  })

  const alterar = (campo: keyof Campos, valor: string) => {
    // O aviso de conflito fica até recarregar: sem isso, digitar esconderia a única saída.
    if (!conflito) setErro(null)
    setCampos((atuais) => ({ ...atuais, [campo]: valor }))
  }

  const enviar = (evento: FormEvent) => {
    evento.preventDefault()
    if (salvando || recarregando || conflito) return
    // Sem mudança não há o que salvar: enviar deixaria um "Alterado" vazio no histórico.
    if (!mudou) {
      onFechar()
      return
    }
    const invalido = erroDosCampos(campos)
    if (invalido) {
      setErro(invalido)
      return
    }
    salvar()
  }

  return (
    <Dialog
      open
      onClose={salvando ? undefined : onFechar}
      fullWidth
      maxWidth="sm"
      aria-labelledby="titulo-editar-ordem"
    >
      <DialogTitle id="titulo-editar-ordem">Editar ordem {ordem.codigo}</DialogTitle>
      <Box component="form" onSubmit={enviar} noValidate sx={{ display: 'contents' }}>
        <DialogContent dividers>
          {erro && (
            // Em tela estreita o botão desce para a linha de baixo, em vez de espremer a mensagem.
            <Alert
              severity={conflito ? 'warning' : 'error'}
              sx={{ mb: 2, flexWrap: 'wrap', '& .MuiAlert-message': { flex: '1 1 160px' } }}
              action={
                conflito ? (
                  <Button
                    color="inherit"
                    size="small"
                    sx={{ whiteSpace: 'nowrap' }}
                    onClick={() => carregarVersaoAtual()}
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
          <Typography variant="body2" sx={{ color: 'text.secondary', mb: 2 }}>
            Só é possível editar enquanto a ordem está em planejamento. Código, material e tipo não mudam.
          </Typography>
          <Grid container spacing={2}>
            <Grid size={{ xs: 12, sm: 6 }}>
              <TextField
                label="Quantidade *"
                value={campos.quantidade}
                fullWidth
                onChange={(e) => alterar('quantidade', apenasDigitosSemZeroAEsquerda(e.target.value))}
                slotProps={{
                  htmlInput: { inputMode: 'numeric', maxLength: 9, 'aria-required': true },
                  input: unidadeDeMedida
                    ? { endAdornment: <InputAdornment position="end">{unidadeDeMedida}</InputAdornment> }
                    : undefined,
                }}
              />
            </Grid>
            <Grid size={{ xs: 12, sm: 6 }}>
              <TextField
                select
                label="Versão da lista técnica (BOM) *"
                value={campos.listaTecnicaId}
                fullWidth
                onChange={(e) => alterar('listaTecnicaId', e.target.value)}
                error={listasQuery.isError}
                helperText={listasQuery.isError ? 'Não foi possível carregar as outras versões da lista.' : undefined}
              >
                <MenuItem value={lida.listaTecnicaId}>
                  {nomeDaListaLida ?? 'Versão atual'}
                  {listaLida?.status === 'OBSOLETA' ? ' (fora de uso)' : ''}
                </MenuItem>
                {outrasVersoesEmUso.map((l) => (
                  <MenuItem key={l.id} value={l.id}>
                    {l.versao}
                  </MenuItem>
                ))}
              </TextField>
            </Grid>
            {refazConsumo && (
              <Grid size={12}>
                <Alert severity="info">Ao salvar, o consumo planejado da ordem é recalculado.</Alert>
              </Grid>
            )}
            {refazConsumo && listaEscolhida && (
              <Grid size={12}>
                <PreviaDoConsumo lista={listaEscolhida} quantidadeDaOrdem={Number(campos.quantidade)} />
              </Grid>
            )}
            <Grid size={12}>
              <CampoCentroDeTrabalho
                atual={lida.centroDeTrabalho}
                valor={campos.centroDeTrabalho}
                onChange={(centro) => alterar('centroDeTrabalho', centro)}
              />
            </Grid>
            <Grid size={{ xs: 12, sm: 6 }}>
              <TextField
                label="Início planejado *"
                type="date"
                value={campos.inicioPlanejado}
                fullWidth
                onChange={(e) => alterar('inicioPlanejado', e.target.value)}
                slotProps={{ inputLabel: { shrink: true } }}
              />
            </Grid>
            <Grid size={{ xs: 12, sm: 6 }}>
              <TextField
                label="Fim planejado *"
                type="date"
                value={campos.fimPlanejado}
                fullWidth
                onChange={(e) => alterar('fimPlanejado', e.target.value)}
                slotProps={{ inputLabel: { shrink: true } }}
              />
            </Grid>
          </Grid>
        </DialogContent>
        <DialogActions sx={{ px: 3, py: 2 }}>
          <Button onClick={onFechar} disabled={salvando}>
            Cancelar
          </Button>
          <Button type="submit" variant="contained" disabled={salvando || recarregando || conflito}>
            {salvando ? 'Salvando…' : 'Salvar'}
          </Button>
        </DialogActions>
      </Box>
    </Dialog>
  )
}
