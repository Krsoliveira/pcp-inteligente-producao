import type { ReactNode } from 'react'
import Box from '@mui/material/Box'
import Grid from '@mui/material/Grid'
import Typography from '@mui/material/Typography'
import { useQuery } from '@tanstack/react-query'
import { pesquisarLotes } from '../../api/lotes'
import { pesquisarOrdens } from '../../api/ordens'
import { consultarConsumoDeOrdens } from '../../api/relatorios'
import { usePermissoes } from '../../hooks/usePermissoes'
import { corDoDesvio, doMaiorDesvio, textoDoPercentual } from '../../utils/desvio'
import { contagem, diaDaquiA, diasAte, prazoDeValidade } from '../../utils/formatacao'
import { formatarPercentual } from '../../utils/percentual'
import { montarBusca } from '../../utils/url'
import type { Permissao } from '../../types'
import { BlocoDeAtencao } from './BlocoDeAtencao'

const CASOS_POR_BLOCO = 5
const ATUALIZACAO_EM_MS = 30_000
const DESVIO_MINIMO = 5
const DIAS_DO_DESVIO = 30

/** Cada bloco só aparece para quem pode abrir a lista dele; o servidor exige a mesma permissão na consulta. */
const BLOCOS: { permissao: Permissao; Bloco: () => ReactNode }[] = [
  { permissao: 'ORDEM_VISUALIZAR', Bloco: OrdensAtrasadas },
  { permissao: 'ESTOQUE_VISUALIZAR', Bloco: LotesVencendo },
  { permissao: 'RELATORIO_CONSUMO_VISUALIZAR', Bloco: ConsumosComDesvio },
]

/** O que pede decisão hoje (ADR-0022, fase 3). Usa as consultas das listas, para o total ser sempre o mesmo. */
export function PainelDeAtencao() {
  const { tem } = usePermissoes()
  const visiveis = BLOCOS.filter(({ permissao }) => tem(permissao))
  if (visiveis.length === 0) return null

  return (
    <Box component="section" aria-label="Precisa de atenção" sx={{ mb: 3 }}>
      <Typography variant="h6" component="h2" sx={{ mb: 1.5 }}>
        Precisa de atenção
      </Typography>
      <Grid container spacing={2}>
        {visiveis.map(({ permissao, Bloco }) => (
          <Grid key={permissao} size={{ xs: 12, lg: 12 / visiveis.length }}>
            <Bloco />
          </Grid>
        ))}
      </Grid>
    </Box>
  )
}

function OrdensAtrasadas() {
  const consulta = useQuery({
    queryKey: ['ordens', 'atencao'],
    queryFn: () =>
      pesquisarOrdens({ atrasadas: true, ordenacao: 'FIM_PLANEJADO', pagina: 0, tamanho: CASOS_POR_BLOCO }),
    refetchInterval: ATUALIZACAO_EM_MS,
  })
  return (
    <BlocoDeAtencao
      titulo="Ordens atrasadas"
      regra="Abertas depois do fim planejado"
      vazio="Nenhuma ordem atrasada."
      consulta={consulta}
      total={consulta.data?.total}
      verTodos="/ordens/resultados?atrasadas=true"
      casos={(consulta.data?.itens ?? []).map((o) => ({
        chave: o.id,
        titulo: o.codigo,
        para: `/ordens/${o.id}`,
        detalhe: o.centroDeTrabalho,
        urgencia: contagem(-diasAte(o.fimPlanejado), 'dia', 'dias'),
        cor: 'error.main',
      }))}
    />
  )
}

function LotesVencendo() {
  const consulta = useQuery({
    queryKey: ['lotes', 'atencao'],
    queryFn: () => pesquisarLotes({ vencendo: true, pagina: 0, tamanho: CASOS_POR_BLOCO }),
    refetchInterval: ATUALIZACAO_EM_MS,
  })
  return (
    <BlocoDeAtencao
      titulo="Lotes vencendo"
      regra="Disponíveis, com saldo e que vencem em até 30 dias"
      vazio="Nenhum lote vence nos próximos 30 dias."
      consulta={consulta}
      total={consulta.data?.total}
      verTodos="/lotes/resultados?vencendo=true"
      casos={(consulta.data?.itens ?? []).map((l) => ({
        chave: l.id,
        titulo: l.numeroLote,
        para: `/lotes/${l.id}`,
        detalhe: l.materialDescricao ?? '',
        urgencia: prazoDeValidade(diasAte(l.dataValidade)),
        cor: 'warning.main',
      }))}
    />
  )
}

function ConsumosComDesvio() {
  const { tem } = usePermissoes()
  const de = diaDaquiA(-DIAS_DO_DESVIO)
  const ate = diaDaquiA(0)
  const consulta = useQuery({
    queryKey: ['relatorios', 'consumo-de-ordens', de, ate, DESVIO_MINIMO],
    queryFn: () => consultarConsumoDeOrdens(de, ate, DESVIO_MINIMO),
    refetchInterval: ATUALIZACAO_EM_MS,
  })
  return (
    <BlocoDeAtencao
      titulo="Consumos com desvio"
      regra={`${formatarPercentual(DESVIO_MINIMO)} ou mais, em ordens concluídas com fim planejado nos últimos ${DIAS_DO_DESVIO} dias`}
      vazio={`Nenhum desvio de ${formatarPercentual(DESVIO_MINIMO)} ou mais nos últimos ${DIAS_DO_DESVIO} dias.`}
      consulta={consulta}
      total={consulta.data?.linhas.length}
      verTodos={`/relatorios/consumo-de-ordens${montarBusca({ de, ate, desvioMinimo: DESVIO_MINIMO })}`}
      casos={doMaiorDesvio(consulta.data?.linhas ?? [])
        .slice(0, CASOS_POR_BLOCO)
        .map((l) => ({
          chave: `${l.ordemId}-${l.componenteCodigo}`,
          titulo: l.ordemCodigo,
          para: tem('ORDEM_VISUALIZAR') ? `/ordens/${l.ordemId}` : undefined,
          detalhe: l.componenteDescricao,
          urgencia: textoDoPercentual(l),
          cor: corDoDesvio(l.desvio),
        }))}
    />
  )
}
