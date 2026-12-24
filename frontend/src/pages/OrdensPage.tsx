import { useState } from 'react'
import { SePermitido } from '../components/SePermitido'
import { usePermissoes } from '../hooks/usePermissoes'
import { useNavigate } from 'react-router-dom'
import Alert from '@mui/material/Alert'
import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import Skeleton from '@mui/material/Skeleton'
import Snackbar from '@mui/material/Snackbar'
import AddIcon from '@mui/icons-material/Add'
import ListAltIcon from '@mui/icons-material/ListAlt'
import { useQuery } from '@tanstack/react-query'
import { pesquisarOrdens } from '../api/ordens'
import { ResumoDaTabela, useTabelaInterativa } from '../components/consulta/TabelaInterativa'
import { OrdemTable, colunasDeOrdens } from '../components/OrdemTable'
import { CriarOrdemDialog } from '../components/CriarOrdemDialog'
import { AtualizarStatusDialog } from '../components/AtualizarStatusDialog'
import { PageHeader } from '../components/PageHeader'
import { EmptyState } from '../components/EmptyState'
import { PainelDeConsulta } from '../components/consulta/PainelDeConsulta'
import { CartaoDeRecentes } from '../components/consulta/CartaoDeRecentes'
import { CamposFiltroOrdens } from '../components/ordens/CamposFiltroOrdens'
import { mensagemDeErroAoCarregar } from '../utils/mensagensDeErro'
import { periodoInvertido } from '../components/consulta/CamposDePeriodo'
import { montarBusca } from '../utils/url'
import type { OrdemProducao, StatusOrdem } from '../types'

/** Primeira etapa: escolher o que consultar (ou abrir uma das 10 ordens mais recentes). */
export function OrdensPage() {
  const { tem } = usePermissoes()
  const navigate = useNavigate()
  const [dialogCriarAberto, setDialogCriarAberto] = useState(false)
  const [criada, setCriada] = useState<OrdemProducao | null>(null)
  const [ordemSelecionada, setOrdemSelecionada] = useState<OrdemProducao | null>(null)
  const [busca, setBusca] = useState('')
  const [status, setStatus] = useState<StatusOrdem | 'TODAS'>('TODAS')
  const [de, setDe] = useState('')
  const [ate, setAte] = useState('')

  const recentes = useQuery({
    queryKey: ['ordens', 'recentes', 10],
    queryFn: () => pesquisarOrdens({ pagina: 0, tamanho: 10 }),
  })

  const itensRecentes = recentes.data?.itens ?? []
  const tabela = useTabelaInterativa(itensRecentes, colunasDeOrdens)

  const verResultados = (filtros: Record<string, string | undefined> = {}) =>
    navigate({ pathname: '/ordens/resultados', search: montarBusca(filtros) })
  const pesquisar = () => {
    if (periodoInvertido(de, ate)) return
    verResultados({ busca: busca.trim(), status: status === 'TODAS' ? undefined : status, de, ate })
  }
  const limpar = () => {
    setBusca('')
    setStatus('TODAS')
    setDe('')
    setAte('')
  }

  return (
    <Box>
      <PageHeader
        titulo="Ordens de produção"
        subtitulo="Pesquise por código, status ou período de início, ou abra uma das mais recentes"
        breadcrumbs={[{ label: 'Produção' }, { label: 'Ordens' }]}
        action={
          <SePermitido qualquer={['ORDEM_CRIAR']}>
            <Button variant="contained" startIcon={<AddIcon />} onClick={() => setDialogCriarAberto(true)}>
              Nova ordem
            </Button>
          </SePermitido>
        }
      />

      <PainelDeConsulta onPesquisar={pesquisar} onLimpar={limpar}>
        <CamposFiltroOrdens
          busca={busca}
          onBusca={setBusca}
          status={status}
          onStatus={setStatus}
          de={de}
          onDe={setDe}
          ate={ate}
          onAte={setAte}
        />
      </PainelDeConsulta>

      <CartaoDeRecentes titulo="10 ordens mais recentes" onVerTodas={() => verResultados()}>
        {recentes.isLoading ? (
          <Skeleton variant="rounded" height={320} sx={{ m: 2 }} />
        ) : recentes.isError ? (
          <Alert severity="error" sx={{ m: 2 }}>
            {mensagemDeErroAoCarregar(recentes.error, 'Não foi possível carregar as ordens.')}
          </Alert>
        ) : (recentes.data?.itens.length ?? 0) === 0 ? (
          <EmptyState
            Icone={ListAltIcon}
            titulo="Nenhuma ordem cadastrada"
            acaoLabel={tem('ORDEM_CRIAR') ? 'Criar primeira ordem' : undefined}
            onAcao={() => setDialogCriarAberto(true)}
          />
        ) : (
          <>
            <ResumoDaTabela
              exibidas={tabela.linhas.length}
              naPagina={itensRecentes.length}
              filtrando={tabela.controle.filtrando}
              onLimpar={tabela.controle.limparFiltros}
            />
            <OrdemTable ordens={tabela.linhas} onAtualizarStatus={setOrdemSelecionada} controle={tabela.controle} />
          </>
        )}
      </CartaoDeRecentes>

      <CriarOrdemDialog aberto={dialogCriarAberto} onFechar={() => setDialogCriarAberto(false)} onCriada={setCriada} />
      <Snackbar
        open={!!criada}
        autoHideDuration={6000}
        onClose={() => setCriada(null)}
        anchorOrigin={{ vertical: 'bottom', horizontal: 'center' }}
      >
        <Alert
          severity="success"
          variant="filled"
          onClose={() => setCriada(null)}
          action={
            criada && (
              <Button color="inherit" size="small" onClick={() => navigate(`/ordens/${criada.id}`)}>
                Ver ordem
              </Button>
            )
          }
        >
          Ordem {criada?.codigo} criada.
        </Alert>
      </Snackbar>
      <AtualizarStatusDialog ordem={ordemSelecionada} onFechar={() => setOrdemSelecionada(null)} />
    </Box>
  )
}
