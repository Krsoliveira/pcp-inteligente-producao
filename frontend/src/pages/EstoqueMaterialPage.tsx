import { useRef, useState } from 'react'
import { useParams } from 'react-router-dom'
import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import Card from '@mui/material/Card'
import CardContent from '@mui/material/CardContent'
import Grid from '@mui/material/Grid'
import TextField from '@mui/material/TextField'
import MenuItem from '@mui/material/MenuItem'
import Skeleton from '@mui/material/Skeleton'
import Alert from '@mui/material/Alert'
import Typography from '@mui/material/Typography'
import AllInboxIcon from '@mui/icons-material/AllInboxOutlined'
import { useQuery } from '@tanstack/react-query'
import { consultarEstoque } from '../api/estoque'
import { listarLotesPorMaterial } from '../api/lotes'
import { PageHeader } from '../components/PageHeader'
import { EmptyState } from '../components/EmptyState'
import { PaginacaoTabela } from '../components/PaginacaoTabela'
import { usePaginacaoLocal } from '../hooks/usePaginacaoLocal'
import { KpiCard } from '../components/KpiCard'
import { usePermissoes } from '../hooks/usePermissoes'
import { EstoqueMinimoDialog } from '../components/suprimentos/EstoqueMinimoDialog'
import { TabelaLotes } from '../components/suprimentos/TabelaLotes'
import { formatarCodigoMaterial, formatarData, formatarQuantidade } from '../utils/formatacao'
import { TIPO_MATERIAL_LABEL, type Lote, type PosicaoEstoque, type StatusLote } from '../types'
import { mensagemDeErroAoCarregar } from '../utils/mensagensDeErro'

/** Um status só, todos, ou os lotes que formam o saldo indisponível. */
type FiltroDeLotes = StatusLote | 'TODOS' | 'INDISPONIVEIS'

/** A mesma conta do servidor para o saldo indisponível. */
const estaIndisponivel = (lote: Lote) => lote.saldo > 0 && (lote.status !== 'DISPONIVEL' || lote.validadeExpirada)

const atendeAoFiltro = (lote: Lote, filtro: FiltroDeLotes) =>
  filtro === 'TODOS' || (filtro === 'INDISPONIVEIS' ? estaIndisponivel(lote) : lote.status === filtro)

function situacaoDoMinimo({ estoqueMinimo, abaixoDoMinimo }: PosicaoEstoque) {
  if (estoqueMinimo === null) return 'Sem aviso de saldo baixo'
  return abaixoDoMinimo ? 'Abaixo do mínimo' : 'O saldo disponível atende'
}

/** Estoque de um material: posição e todos os lotes (de compra e de produção). */
export function EstoqueMaterialPage() {
  const { materialId } = useParams<{ materialId: string }>()
  const [status, setStatus] = useState<FiltroDeLotes>('DISPONIVEL')
  const { tem } = usePermissoes()
  const [definindoMinimo, setDefinindoMinimo] = useState(false)
  const cartaoDosLotes = useRef<HTMLDivElement>(null)
  const [busca, setBusca] = useState('')

  const estoqueQuery = useQuery({ queryKey: ['estoque'], queryFn: consultarEstoque })
  const lotesQuery = useQuery({
    queryKey: ['lotes', 'material', materialId],
    queryFn: () => listarLotesPorMaterial(materialId!),
    enabled: !!materialId,
  })
  const posicao = estoqueQuery.data?.find((p) => p.materialId === materialId)
  const lotes = lotesQuery.data ?? []
  const termo = busca.trim().toLowerCase()
  const filtrados = lotes.filter((l) => atendeAoFiltro(l, status)
    && (termo === '' || l.numeroLote.toLowerCase().includes(termo) || (l.notaFiscal ?? '').toLowerCase().includes(termo)
      || (l.fornecedor ?? '').toLowerCase().includes(termo)))

  const paginacao = usePaginacaoLocal(filtrados)

  if (estoqueQuery.isLoading) return <Skeleton variant="rounded" height={320} />
  if (estoqueQuery.isError || !posicao) return <Alert severity="error">{mensagemDeErroAoCarregar(estoqueQuery.error, 'Material não encontrado.')}</Alert>

  const codigo = formatarCodigoMaterial(posicao.codigo)
  const unidade = posicao.unidadeDeMedida
  const temMinimo = posicao.estoqueMinimo !== null

  const verLotesIndisponiveis = () => {
    setStatus('INDISPONIVEIS')
    setBusca('')
    // O foco leva junto quem usa teclado ou leitor de tela, e o navegador rola até lá.
    cartaoDosLotes.current?.focus()
  }

  return (
    <Box>
      <PageHeader
        titulo={`${codigo} — ${posicao.descricao}`}
        subtitulo={`${TIPO_MATERIAL_LABEL[posicao.tipo]} · ${unidade}`}
        breadcrumbs={[{ label: 'Suprimentos' }, { label: 'Estoque', href: '/estoque' }, { label: codigo }]}
      />

      <Grid container spacing={2} sx={{ mb: 2 }}>
        <Grid size={{ xs: 12, sm: 6, md: 4 }}>
          <KpiCard titulo="Disponível" valor={formatarQuantidade(posicao.saldoDisponivel, unidade)}
            subtitulo={`${posicao.lotesDisponiveis} ${posicao.lotesDisponiveis === 1 ? 'lote' : 'lotes'}`}
          />
        </Grid>
        <Grid size={{ xs: 12, sm: 6, md: 4 }}>
          <KpiCard titulo="Estoque mínimo" valor={temMinimo ? formatarQuantidade(posicao.estoqueMinimo, unidade) : 'Não definido'}
            subtitulo={situacaoDoMinimo(posicao)} tom={posicao.abaixoDoMinimo ? 'atencao' : undefined}
            acao={tem('MATERIAL_DEFINIR_ESTOQUE_MINIMO') && (
              <Button size="small" variant="outlined" onClick={() => setDefinindoMinimo(true)}>{temMinimo ? 'Alterar mínimo' : 'Definir mínimo'}</Button>
            )} />
        </Grid>
        <Grid size={{ xs: 12, sm: 6, md: 4 }}>
          <KpiCard titulo="Indisponível" valor={formatarQuantidade(posicao.saldoIndisponivel, unidade)}
            subtitulo="Bloqueado ou vencido" tom={posicao.saldoIndisponivel > 0 ? 'atencao' : undefined} />
        </Grid>
        <Grid size={{ xs: 12, sm: 6 }}>
          <KpiCard titulo="Próximo vencimento" valor={formatarData(posicao.proximoVencimento)}
            subtitulo="Entre os lotes disponíveis" />
        </Grid>
        <Grid size={{ xs: 12, md: 6 }}>
          <KpiCard titulo="Lotes" valor={String(lotes.length)} subtitulo="De qualquer status" />
        </Grid>
      </Grid>

      {posicao.saldoIndisponivel > 0 && (
        <Alert severity="info" sx={{ mb: 2, flexWrap: 'wrap', '& .MuiAlert-message': { flex: '1 1 240px' } }}
          action={<Button color="inherit" size="small" sx={{ whiteSpace: 'nowrap' }} onClick={verLotesIndisponiveis}>Ver esses lotes</Button>}>
          {formatarQuantidade(posicao.saldoIndisponivel, unidade)} em lotes bloqueados ou vencidos. Essa quantidade não conta como saldo
          {temMinimo ? ' nem entra na comparação com o mínimo.' : '.'}
        </Alert>
      )}

      <Card ref={cartaoDosLotes} tabIndex={-1} role="region" aria-label="Lotes do material"
        sx={{ '&:focus-visible': { outline: '2px solid', outlineColor: 'primary.main' } }}>
        <CardContent sx={{ display: 'flex', gap: 2, flexWrap: 'wrap', borderBottom: '1px solid', borderColor: 'divider' }}>
          <TextField placeholder="Buscar por lote, nota fiscal ou fornecedor…" value={busca}
            onChange={(e) => setBusca(e.target.value)} sx={{ flex: 1, minWidth: 220 }} />
          <TextField select label="Status" value={status} onChange={(e) => setStatus(e.target.value as FiltroDeLotes)}
            sx={{ minWidth: 160 }}>
            <MenuItem value="TODOS">Todos</MenuItem>
            <MenuItem value="DISPONIVEL">Disponível</MenuItem>
            <MenuItem value="INDISPONIVEIS">Bloqueado ou vencido, com saldo</MenuItem>
            <MenuItem value="BLOQUEADO">Bloqueado</MenuItem>
            <MenuItem value="CONSUMIDO">Consumido</MenuItem>
            <MenuItem value="VENCIDO">Vencido</MenuItem>
          </TextField>
        </CardContent>
        {lotesQuery.isLoading ? (
          <Skeleton variant="rounded" height={240} sx={{ m: 2 }} />
        ) : lotesQuery.isError ? (
          <Alert severity="error" sx={{ m: 2 }}>Não foi possível carregar os lotes.</Alert>
        ) : filtrados.length === 0 ? (
          <EmptyState Icone={AllInboxIcon} titulo="Nenhum lote"
            descricao={lotes.length > 0 ? 'Nenhum lote atende aos filtros.' : 'Este material ainda não teve entrada.'} />
        ) : (
          <>
            <TabelaLotes lotes={paginacao.visiveis} coluna="origem" />
            <PaginacaoTabela total={paginacao.total} pagina={paginacao.pagina} tamanho={paginacao.tamanho}
              onPagina={paginacao.setPagina} onTamanho={paginacao.setTamanho} />
            <Typography
              variant="caption"
              sx={{ color: 'text.secondary', display: 'block', px: 2, pb: 1 }}>
              {filtrados.length} de {lotes.length} lotes
            </Typography>
          </>
        )}
      </Card>

      {definindoMinimo && <EstoqueMinimoDialog posicao={posicao} onFechar={() => setDefinindoMinimo(false)} />}
    </Box>
  )
}
