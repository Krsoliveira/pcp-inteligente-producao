import { useState } from 'react'
import { alpha } from '@mui/material/styles'
import { usePermissoes } from '../hooks/usePermissoes'
import { useParams, Link as RouterLink } from 'react-router-dom'
import Link from '@mui/material/Link'
import Box from '@mui/material/Box'
import Card from '@mui/material/Card'
import CardContent from '@mui/material/CardContent'
import Grid from '@mui/material/Grid'
import Typography from '@mui/material/Typography'
import Button from '@mui/material/Button'
import Skeleton from '@mui/material/Skeleton'
import Alert from '@mui/material/Alert'
import Chip from '@mui/material/Chip'
import Divider from '@mui/material/Divider'
import Table from '@mui/material/Table'
import TableBody from '@mui/material/TableBody'
import TableCell from '@mui/material/TableCell'
import TableContainer from '@mui/material/TableContainer'
import TableHead from '@mui/material/TableHead'
import TableRow from '@mui/material/TableRow'
import Dialog from '@mui/material/Dialog'
import DialogTitle from '@mui/material/DialogTitle'
import DialogContent from '@mui/material/DialogContent'
import DialogActions from '@mui/material/DialogActions'
import TextField from '@mui/material/TextField'
import IconButton from '@mui/material/IconButton'
import Tooltip from '@mui/material/Tooltip'
import CheckCircleOutlineIcon from '@mui/icons-material/CheckCircleOutlined'
import EditIcon from '@mui/icons-material/Edit'
import UndoIcon from '@mui/icons-material/Undo'
import WarningAmberIcon from '@mui/icons-material/WarningAmber'
import DoneAllIcon from '@mui/icons-material/DoneAll'
import AllInboxIcon from '@mui/icons-material/AllInboxOutlined'
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query'
import { buscarOrdemPorId, concluirOrdem } from '../api/ordens'
import { listarConsumosPorOrdem } from '../api/consumos'
import { listarLotesPorOrdem } from '../api/lotes'
import { buscarListaTecnicaPorId } from '../api/listasTecnicas'
import { buscarMaterialPorId, listarMateriais } from '../api/materiais'
import { PageHeader } from '../components/PageHeader'
import { StatusOrdemBadge, StatusLoteBadge } from '../components/StatusBadge'
import { AtualizarStatusDialog } from '../components/AtualizarStatusDialog'
import { InfoRow } from '../components/InfoRow'
import { RegistrarConsumoDialog } from '../components/consumo/RegistrarConsumoDialog'
import { EstornarConsumoDialog } from '../components/consumo/EstornarConsumoDialog'
import { EditarOrdemDialog } from '../components/ordens/EditarOrdemDialog'
import { HistoricoAuditoria } from '../components/HistoricoAuditoria'
import { invalidarDadosDaOrdem } from '../api/invalidacao'
import {
  formatarCodigoMaterial,
  formatarData,
  formatarDataHora,
  formatarQuantidade,
  hojeIso,
} from '../utils/formatacao'
import type { ConsumoMaterial, ConcluirOrdemRequest } from '../types'
import { mensagemDeErroDaApi } from '../utils/mensagensDeErro'
import { mensagemDeErroAoCarregar } from '../utils/mensagensDeErro'

export function OrdemDetalhePage() {
  const { id } = useParams<{ id: string }>()
  const queryClient = useQueryClient()
  const [consumoSelecionado, setConsumoSelecionado] = useState<ConsumoMaterial | null>(null)
  const [consumoAEstornar, setConsumoAEstornar] = useState<ConsumoMaterial | null>(null)
  const { tem } = usePermissoes()
  const [dialogConcluir, setDialogConcluir] = useState(false)
  const [dialogStatus, setDialogStatus] = useState(false)
  const [editando, setEditando] = useState(false)

  const ordemQuery = useQuery({
    queryKey: ['ordem', id],
    queryFn: () => buscarOrdemPorId(id!),
    enabled: !!id,
  })

  const consumosQuery = useQuery({
    queryKey: ['consumos', id],
    queryFn: () => listarConsumosPorOrdem(id!),
    enabled: !!id && tem('CONSUMO_VISUALIZAR'),
  })

  const lotesQuery = useQuery({
    queryKey: ['lotes-ordem', id],
    queryFn: () => listarLotesPorOrdem(id!),
    enabled: !!id && tem('ESTOQUE_VISUALIZAR'),
  })

  const listaTecnicaQuery = useQuery({
    queryKey: ['lista-tecnica', ordemQuery.data?.listaTecnicaId],
    queryFn: () => buscarListaTecnicaPorId(ordemQuery.data!.listaTecnicaId),
    enabled: !!ordemQuery.data?.listaTecnicaId,
  })

  // Catálogo de materiais (compartilhado em cache) para exibir código em vez de ID.
  const materiaisQuery = useQuery({
    queryKey: ['materiais'],
    queryFn: listarMateriais,
    enabled: tem('MATERIAL_VISUALIZAR'),
  })
  const materialPorId = new Map((materiaisQuery.data ?? []).map((m) => [m.id, m]))
  /** Nome do material em texto, para o leitor de tela dizer de qual linha é o botão. */
  const nomeDoMaterial = (id: string) => {
    const m = materialPorId.get(id)
    return m ? `${formatarCodigoMaterial(m.codigo)} ${m.descricao}` : 'material'
  }

  const rotuloMaterial = (id: string) => {
    const m = materialPorId.get(id)
    return (
      <Tooltip title={m?.descricao ?? ''}>
        <Typography variant="body2" sx={{ fontWeight: 500 }}>
          {m ? formatarCodigoMaterial(m.codigo) : '…'}
        </Typography>
      </Tooltip>
    )
  }

  const materialQuery = useQuery({
    queryKey: ['material', ordemQuery.data?.materialId],
    queryFn: () => buscarMaterialPorId(ordemQuery.data!.materialId),
    enabled: !!ordemQuery.data?.materialId && tem('MATERIAL_VISUALIZAR'),
  })

  const invalidar = () => invalidarDadosDaOrdem(queryClient, id)

  const ordem = ordemQuery.data
  const consumos = consumosQuery.data ?? []
  const lotes = lotesQuery.data ?? []
  const listaTecnica = listaTecnicaQuery.data
  const material = materialQuery.data
  // As quantidades da lista valem para a quantidade base, que nem sempre é 1 (ADR-0027).
  const tituloDaQuantidade =
    !listaTecnica || listaTecnica.quantidadeBase === 1
      ? 'Qtd / un'
      : `Qtd para ${formatarQuantidade(listaTecnica.quantidadeBase, material?.unidadeDeMedida)}`

  const todosRegistrados = consumos.length > 0 && consumos.every((c) => c.registrado)
  const todosJustificados = consumos.every((c) => c.justificado)
  const podeConcluir = ordem?.status === 'EM_PRODUCAO' && todosRegistrados && todosJustificados

  if (ordemQuery.isLoading) {
    return (
      <Box>
        <Skeleton variant="rounded" height={60} sx={{ mb: 2 }} />
        <Grid container spacing={2}>
          <Grid size={{ xs: 12, md: 6 }}>
            <Skeleton variant="rounded" height={180} />
          </Grid>
          <Grid size={{ xs: 12, md: 6 }}>
            <Skeleton variant="rounded" height={180} />
          </Grid>
        </Grid>
      </Box>
    )
  }

  if (ordemQuery.isError || !ordem) {
    return <Alert severity="error">{mensagemDeErroAoCarregar(ordemQuery.error, 'Ordem não encontrada.')}</Alert>
  }

  return (
    <Box>
      <PageHeader
        titulo={ordem.codigo}
        subtitulo="Detalhes da ordem de produção"
        breadcrumbs={[{ label: 'Produção' }, { label: 'Ordens', href: '/ordens' }, { label: ordem.codigo }]}
        action={
          <Box sx={{ display: 'flex', gap: 1 }}>
            {ordem.status === 'PLANEJADA' && tem('ORDEM_EDITAR') && (
              <Button variant="outlined" startIcon={<EditIcon />} onClick={() => setEditando(true)}>
                Editar
              </Button>
            )}
            {!['CONCLUIDA', 'CANCELADA'].includes(ordem.status) && tem('ORDEM_ATUALIZAR_STATUS') && (
              <Button variant="outlined" onClick={() => setDialogStatus(true)}>
                Alterar status
              </Button>
            )}
            {podeConcluir && tem('ORDEM_CONCLUIR') && (
              <Button
                variant="contained"
                color="success"
                startIcon={<DoneAllIcon />}
                onClick={() => setDialogConcluir(true)}
              >
                Concluir ordem
              </Button>
            )}
          </Box>
        }
      />

      <Grid container spacing={2}>
        {/* Card: Informações */}
        <Grid size={{ xs: 12, md: 6 }}>
          <Card sx={{ height: '100%' }}>
            <CardContent sx={{ p: 3 }}>
              <Typography variant="subtitle2" gutterBottom>
                Informações da ordem
              </Typography>
              <Divider sx={{ mb: 2 }} />
              <Grid container spacing={1.5}>
                <InfoRow label="Status">
                  <StatusOrdemBadge status={ordem.status} size="medium" />
                </InfoRow>
                <InfoRow label="Material">
                  {material ? (
                    `${formatarCodigoMaterial(material.codigo)} — ${material.descricao}`
                  ) : (
                    <Skeleton width={140} />
                  )}
                </InfoRow>
                <InfoRow label="Lista técnica">
                  <Chip
                    label={listaTecnica?.versao ?? '…'}
                    size="small"
                    variant="outlined"
                    sx={{ fontFamily: 'monospace', fontSize: '0.75rem' }}
                  />
                </InfoRow>
                <InfoRow label="Centro de trabalho">{ordem.centroDeTrabalho}</InfoRow>
                <InfoRow label="Quantidade planejada">
                  {formatarQuantidade(ordem.quantidade, material?.unidadeDeMedida)}
                </InfoRow>
                {ordem.quantidadeProduzida != null && (
                  <InfoRow label="Quantidade produzida">
                    <Typography variant="body2" sx={{ fontWeight: 600, color: 'success.main' }}>
                      {formatarQuantidade(ordem.quantidadeProduzida, material?.unidadeDeMedida)}
                    </Typography>
                  </InfoRow>
                )}
                <InfoRow label="Início planejado">{formatarData(ordem.inicioPlanejado)}</InfoRow>
                <InfoRow label="Fim planejado">
                  <Box sx={{ display: 'flex', alignItems: 'center', gap: 0.75 }}>
                    <Typography variant="body2">{formatarData(ordem.fimPlanejado)}</Typography>
                    {ordem.atrasada && (
                      <Chip label="Atrasada" size="small" color="error" sx={{ height: 18, fontSize: '0.65rem' }} />
                    )}
                  </Box>
                </InfoRow>
                <InfoRow label="Criada por">{`${ordem.criadaPor} · ${formatarDataHora(ordem.criadaEm)}`}</InfoRow>
                <InfoRow label="Última alteração">{`${ordem.atualizadaPor} · ${formatarDataHora(ordem.atualizadaEm)}`}</InfoRow>
              </Grid>
            </CardContent>
          </Card>
        </Grid>

        {/* Card: BOM */}
        <Grid size={{ xs: 12, md: 6 }}>
          <Card sx={{ height: '100%' }}>
            <CardContent sx={{ p: 3 }}>
              <Typography variant="subtitle2" gutterBottom>
                Lista técnica utilizada
              </Typography>
              <Divider sx={{ mb: 2 }} />
              {!listaTecnica ? (
                <Skeleton variant="rounded" height={100} />
              ) : (
                <TableContainer>
                  <Table size="small">
                    <TableHead>
                      <TableRow>
                        <TableCell>Componente</TableCell>
                        <TableCell align="right">{tituloDaQuantidade}</TableCell>
                        <TableCell>Un</TableCell>
                      </TableRow>
                    </TableHead>
                    <TableBody>
                      {listaTecnica.itens.map((item) => (
                        <TableRow key={item.id}>
                          <TableCell>{rotuloMaterial(item.materialComponenteId)}</TableCell>
                          <TableCell align="right">
                            <Typography variant="body2">{formatarQuantidade(item.quantidadePlanejada)}</Typography>
                          </TableCell>
                          <TableCell>
                            <Typography variant="body2" sx={{ color: 'text.secondary' }}>
                              {item.unidadeDeMedida}
                            </Typography>
                          </TableCell>
                        </TableRow>
                      ))}
                    </TableBody>
                  </Table>
                </TableContainer>
              )}
            </CardContent>
          </Card>
        </Grid>

        {/* Card: Consumo de materiais */}
        <Grid size={12}>
          <Card>
            <CardContent sx={{ p: 3 }}>
              <Box sx={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', mb: 2 }}>
                <Typography variant="subtitle2">Consumo de materiais</Typography>
                <Box sx={{ display: 'flex', gap: 1, alignItems: 'center' }}>
                  {consumos.length > 0 && (
                    <Typography variant="caption" sx={{ color: 'text.secondary' }}>
                      {consumos.filter((c) => c.registrado).length}/{consumos.length} registrados
                    </Typography>
                  )}
                  {ordem.status === 'EM_PRODUCAO' && tem('CONSUMO_REGISTRAR') && (
                    <Button
                      size="small"
                      variant="contained"
                      component={RouterLink}
                      to={`/ordens/${ordem.id}/lancar-consumo`}
                    >
                      Lançar consumo
                    </Button>
                  )}
                  {!todosRegistrados && ordem.status === 'EM_PRODUCAO' && (
                    <Chip
                      label="Pendente"
                      size="small"
                      color="warning"
                      variant="outlined"
                      sx={{ fontSize: '0.7rem', height: 20 }}
                    />
                  )}
                  {todosRegistrados && todosJustificados && (
                    <Chip
                      icon={<CheckCircleOutlineIcon sx={{ fontSize: '14px !important' }} />}
                      label="Tudo registrado"
                      size="small"
                      color="success"
                      variant="outlined"
                      sx={{ fontSize: '0.7rem', height: 20 }}
                    />
                  )}
                </Box>
              </Box>
              <Divider sx={{ mb: 2 }} />
              {!tem('CONSUMO_VISUALIZAR') ? (
                <Typography variant="body2" sx={{ color: 'text.secondary' }}>
                  O seu perfil não inclui a consulta de consumos de material.
                </Typography>
              ) : consumosQuery.isLoading ? (
                <Skeleton variant="rounded" height={120} />
              ) : consumos.length === 0 ? (
                <Typography variant="body2" sx={{ color: 'text.secondary', py: 2, textAlign: 'center' }}>
                  Nenhum consumo projetado. Verifique a lista técnica.
                </Typography>
              ) : (
                <TableContainer>
                  <Table size="small">
                    <TableHead>
                      <TableRow>
                        <TableCell>Material</TableCell>
                        <TableCell align="right">Planejado</TableCell>
                        <TableCell align="right">Consumido</TableCell>
                        <TableCell align="right">Desvio</TableCell>
                        <TableCell>Un</TableCell>
                        <TableCell>Situação</TableCell>
                        {ordem.status === 'EM_PRODUCAO' && (
                          <TableCell align="center" sx={{ width: 60 }}>
                            Ação
                          </TableCell>
                        )}
                      </TableRow>
                    </TableHead>
                    <TableBody>
                      {consumos.map((c) => {
                        const desvio = c.desvio ?? 0
                        const temDesvio = c.registrado && Math.abs(desvio) > 0.0001
                        return (
                          <TableRow key={c.id}>
                            <TableCell>
                              {rotuloMaterial(c.materialId)}
                              {c.naoPlanejado && (
                                <Tooltip title="Item adicionado ao lançar o consumo; não está na lista técnica">
                                  <Chip
                                    label="Não planejado"
                                    size="small"
                                    variant="outlined"
                                    sx={{ ml: 1, fontSize: '0.65rem', height: 18 }}
                                  />
                                </Tooltip>
                              )}
                            </TableCell>
                            <TableCell align="right">
                              <Typography variant="body2">{formatarQuantidade(c.quantidadePlanejada)}</Typography>
                            </TableCell>
                            <TableCell align="right">
                              {c.registrado ? (
                                <Typography variant="body2">{formatarQuantidade(c.quantidadeConsumida)}</Typography>
                              ) : (
                                <Typography variant="body2" sx={{ color: 'text.secondary' }}>
                                  —
                                </Typography>
                              )}
                            </TableCell>
                            <TableCell align="right">
                              {c.registrado && (
                                <Typography
                                  variant="body2"
                                  sx={{
                                    color: temDesvio ? (desvio > 0 ? 'error.main' : 'warning.main') : 'text.secondary',
                                    fontWeight: temDesvio ? 600 : 400,
                                  }}
                                >
                                  {desvio > 0 ? '+' : ''}
                                  {formatarQuantidade(desvio)}
                                </Typography>
                              )}
                            </TableCell>
                            <TableCell>
                              <Typography variant="body2" sx={{ color: 'text.secondary' }}>
                                {c.unidadeDeMedida}
                              </Typography>
                            </TableCell>
                            <TableCell>
                              {!c.registrado ? (
                                <Chip
                                  label="Pendente"
                                  size="small"
                                  sx={{
                                    bgcolor: (t) => alpha(t.palette.warning.main, 0.08),
                                    color: 'warning.dark',
                                    fontSize: '0.65rem',
                                    height: 18,
                                    border: 'none',
                                  }}
                                />
                              ) : !c.justificado ? (
                                <Tooltip title="Desvio sem justificativa">
                                  <Chip
                                    icon={<WarningAmberIcon sx={{ fontSize: '12px !important' }} />}
                                    label="Sem justif."
                                    size="small"
                                    color="error"
                                    sx={{ fontSize: '0.65rem', height: 18 }}
                                  />
                                </Tooltip>
                              ) : (
                                <Chip
                                  icon={<CheckCircleOutlineIcon sx={{ fontSize: '12px !important' }} />}
                                  label="OK"
                                  size="small"
                                  color="success"
                                  sx={{ fontSize: '0.65rem', height: 18 }}
                                />
                              )}
                            </TableCell>
                            {ordem.status === 'EM_PRODUCAO' && (
                              <TableCell align="center">
                                {!c.registrado && tem('CONSUMO_REGISTRAR') && (
                                  <Tooltip title="Registrar consumo">
                                    <IconButton
                                      size="small"
                                      color="primary"
                                      onClick={() => setConsumoSelecionado(c)}
                                      aria-label={`Registrar consumo de ${nomeDoMaterial(c.materialId)}`}
                                    >
                                      <EditIcon sx={{ fontSize: 16 }} />
                                    </IconButton>
                                  </Tooltip>
                                )}
                                {c.registrado && tem('CONSUMO_ESTORNAR') && (
                                  <Tooltip title="Estornar consumo">
                                    <IconButton
                                      size="small"
                                      color="error"
                                      onClick={() => setConsumoAEstornar(c)}
                                      aria-label={`Estornar consumo de ${nomeDoMaterial(c.materialId)}`}
                                    >
                                      <UndoIcon sx={{ fontSize: 16 }} />
                                    </IconButton>
                                  </Tooltip>
                                )}
                              </TableCell>
                            )}
                          </TableRow>
                        )
                      })}
                    </TableBody>
                  </Table>
                </TableContainer>
              )}
            </CardContent>
          </Card>
        </Grid>

        {/* Card: Lote gerado */}
        {lotes.length > 0 && (
          <Grid size={12}>
            <Card>
              <CardContent sx={{ p: 3 }}>
                <Box sx={{ display: 'flex', alignItems: 'center', gap: 1, mb: 2 }}>
                  <AllInboxIcon color="action" fontSize="small" />
                  <Typography variant="subtitle2">Lote gerado</Typography>
                </Box>
                <Divider sx={{ mb: 2 }} />
                {lotes.map((lote) => (
                  <Grid key={lote.id} container spacing={2}>
                    <InfoRow label="Número do lote">
                      <Link
                        component={RouterLink}
                        to={`/lotes/${lote.id}`}
                        variant="body2"
                        sx={{ fontWeight: 600, fontFamily: 'monospace' }}
                      >
                        {lote.numeroLote}
                      </Link>
                    </InfoRow>
                    <InfoRow label="Quantidade">{formatarQuantidade(lote.quantidade, lote.unidadeDeMedida)}</InfoRow>
                    <InfoRow label="Fabricação">{formatarData(lote.dataFabricacao)}</InfoRow>
                    <InfoRow label="Validade">{formatarData(lote.dataValidade)}</InfoRow>
                    <InfoRow label="Status">
                      <StatusLoteBadge status={lote.status} />
                    </InfoRow>
                  </Grid>
                ))}
              </CardContent>
            </Card>
          </Grid>
        )}

        <Grid size={12}>
          <HistoricoAuditoria tipoEntidade="ORDEM_PRODUCAO" entidadeId={ordem.id} titulo="Histórico da ordem" />
        </Grid>
      </Grid>

      {/* Dialog: Registrar consumo */}
      <RegistrarConsumoDialog
        consumo={consumoSelecionado}
        material={consumoSelecionado ? materialPorId.get(consumoSelecionado.materialId) : undefined}
        ordemId={id!}
        onFechar={() => setConsumoSelecionado(null)}
        onSucesso={invalidar}
      />

      {consumoAEstornar && (
        <EstornarConsumoDialog
          consumo={consumoAEstornar}
          nomeDoMaterial={nomeDoMaterial(consumoAEstornar.materialId)}
          ordemId={ordem.id}
          onFechar={() => setConsumoAEstornar(null)}
        />
      )}

      {editando && (
        <EditarOrdemDialog
          ordem={ordem}
          versaoDaListaAtual={listaTecnica?.versao}
          unidadeDeMedida={material?.unidadeDeMedida}
          onFechar={() => setEditando(false)}
        />
      )}

      {/* Dialog: Concluir ordem */}
      <ConcluirOrdemDialog
        aberto={dialogConcluir}
        ordemId={id!}
        onFechar={() => setDialogConcluir(false)}
        onSucesso={() => {
          invalidar()
          setDialogConcluir(false)
        }}
      />

      {/* Dialog: Alterar status */}
      <AtualizarStatusDialog
        ordem={dialogStatus ? ordem : null}
        onFechar={() => {
          setDialogStatus(false)
          invalidar()
        }}
      />
    </Box>
  )
}

// ---- Dialog: Concluir ordem ----

interface ConcluirOrdemDialogProps {
  aberto: boolean
  ordemId: string
  onFechar: () => void
  onSucesso: () => void
}

function ConcluirOrdemDialog({ aberto, ordemId, onFechar, onSucesso }: ConcluirOrdemDialogProps) {
  const hoje = hojeIso()
  const [form, setForm] = useState<ConcluirOrdemRequest>({
    quantidadeProduzida: 0,
    dataFabricacao: hoje,
    dataValidade: '',
  })
  const [erro, setErro] = useState<string | null>(null)

  const { mutate, isPending } = useMutation({
    mutationFn: (payload: ConcluirOrdemRequest) => concluirOrdem(ordemId, payload),
    onSuccess: () => {
      onSucesso()
      setErro(null)
    },
    onError: (err: unknown) => setErro(mensagemDeErroDaApi(err, 'Não foi possível concluir a ordem. Tente novamente.')),
  })

  const handleSubmit = () => {
    if (!form.quantidadeProduzida || !form.dataFabricacao || !form.dataValidade) {
      setErro('Preencha todos os campos.')
      return
    }
    mutate(form)
  }

  return (
    <Dialog open={aberto} onClose={onFechar} fullWidth maxWidth="xs">
      <DialogTitle>Concluir ordem de produção</DialogTitle>
      <DialogContent dividers>
        {erro && (
          <Alert severity="error" sx={{ mb: 2 }}>
            {erro}
          </Alert>
        )}
        <Alert severity="info" sx={{ mb: 2, py: 0.5 }}>
          Um lote rastreável será gerado automaticamente com o número sequencial.
        </Alert>
        <Grid container spacing={2}>
          <Grid size={12}>
            <TextField
              label="Quantidade produzida *"
              type="number"
              value={form.quantidadeProduzida || ''}
              onChange={(e) => setForm((p) => ({ ...p, quantidadeProduzida: Number(e.target.value) }))}
              fullWidth
              slotProps={{ htmlInput: { min: 0.0001, step: 0.0001 } }}
            />
          </Grid>
          <Grid size={{ xs: 12, sm: 6 }}>
            <TextField
              label="Data de fabricação *"
              type="date"
              value={form.dataFabricacao}
              onChange={(e) => setForm((p) => ({ ...p, dataFabricacao: e.target.value }))}
              fullWidth
              slotProps={{ inputLabel: { shrink: true } }}
            />
          </Grid>
          <Grid size={{ xs: 12, sm: 6 }}>
            <TextField
              label="Data de validade *"
              type="date"
              value={form.dataValidade}
              onChange={(e) => setForm((p) => ({ ...p, dataValidade: e.target.value }))}
              fullWidth
              slotProps={{ inputLabel: { shrink: true } }}
              helperText="Defina um prazo mesmo sem vencimento natural."
            />
          </Grid>
        </Grid>
      </DialogContent>
      <DialogActions sx={{ px: 3, py: 2 }}>
        <Button onClick={onFechar} disabled={isPending}>
          Cancelar
        </Button>
        <Button variant="contained" color="success" onClick={handleSubmit} disabled={isPending}>
          {isPending ? 'Concluindo…' : 'Confirmar conclusão'}
        </Button>
      </DialogActions>
    </Dialog>
  )
}
