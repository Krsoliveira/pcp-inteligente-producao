import { useState } from 'react'
import Alert from '@mui/material/Alert'
import Box from '@mui/material/Box'
import Card from '@mui/material/Card'
import Skeleton from '@mui/material/Skeleton'
import WarehouseIcon from '@mui/icons-material/WarehouseOutlined'
import { pesquisarLotes } from '../api/lotes'
import { EmptyState } from '../components/EmptyState'
import { PageHeader } from '../components/PageHeader'
import { PaginacaoTabela } from '../components/PaginacaoTabela'
import { STATUS_DE_LOTE_VALIDOS } from '../components/StatusBadge'
import { LerQr } from '../components/lotes/LerQr'
import { ImprimirEtiquetas } from '../components/lotes/ImprimirEtiquetas'
import { PainelDeConsulta } from '../components/consulta/PainelDeConsulta'
import { ResumoDaTabela, useTabelaInterativa } from '../components/consulta/TabelaInterativa'
import { CamposFiltroLotes } from '../components/suprimentos/CamposFiltroLotes'
import { TabelaLotes, colunasDeLotes } from '../components/suprimentos/TabelaLotes'
import { useParametrosDaUrl } from '../hooks/useParametrosDaUrl'
import { usePesquisaPaginada } from '../hooks/usePesquisaPaginada'
import { useSelecaoDeLinhas } from '../hooks/useSelecaoDeLinhas'
import { useSincronizarAoMudar } from '../hooks/useSincronizarAoMudar'
import { contagem } from '../utils/formatacao'
import { mensagemDeErroAoCarregar } from '../utils/mensagensDeErro'
import type { StatusLote } from '../types'

/** Lotes de todos os materiais, paginados no servidor; "vencendo" traz primeiro o que vence primeiro. */
export function LotesResultadosPage() {
  const url = useParametrosDaUrl()
  const buscaAplicada = url.texto('busca')
  const statusBruto = url.texto('status') as StatusLote
  const statusAplicado = STATUS_DE_LOTE_VALIDOS.includes(statusBruto) ? statusBruto : undefined
  const vencendoAplicado = url.texto('vencendo') === 'true'

  const [busca, setBusca] = useState(buscaAplicada)
  const [status, setStatus] = useState<StatusLote | 'TODOS'>(statusAplicado ?? 'TODOS')
  const [vencendo, setVencendo] = useState(vencendoAplicado)
  useSincronizarAoMudar([buscaAplicada, statusAplicado, vencendoAplicado], () => {
    setBusca(buscaAplicada)
    setStatus(statusAplicado ?? 'TODOS')
    setVencendo(vencendoAplicado)
  })

  const {
    itens: lotes,
    total,
    pagina,
    tamanho,
    isLoading,
    isError,
    error,
    isPlaceholderData,
    falhouSemDados,
  } = usePesquisaPaginada({
    url,
    chave: ['lotes', 'pesquisa', buscaAplicada, statusAplicado, vencendoAplicado],
    consultar: ({ pagina, tamanho }) =>
      pesquisarLotes({
        busca: buscaAplicada || undefined,
        status: statusAplicado,
        vencendo: vencendoAplicado || undefined,
        pagina,
        tamanho,
      }),
  })
  const tabela = useTabelaInterativa(lotes, colunasDeLotes)
  const selecao = useSelecaoDeLinhas(tabela.linhas.map((l) => l.id))
  const filtrando = buscaAplicada !== '' || statusAplicado !== undefined || vencendoAplicado

  const aplicar = (soVencendo: boolean) =>
    url.atualizar({
      busca: busca.trim(),
      status: status === 'TODOS' ? undefined : status,
      vencendo: soVencendo ? 'true' : undefined,
      pagina: undefined,
    })
  // O interruptor aplica na hora, com o que já estiver digitado, como se apertasse Pesquisar.
  const alternarVencendo = (soVencendo: boolean) => {
    setVencendo(soVencendo)
    aplicar(soVencendo)
  }
  const limpar = () => {
    setBusca('')
    setStatus('TODOS')
    setVencendo(false)
    url.atualizar({ busca: undefined, status: undefined, vencendo: undefined, pagina: undefined })
  }

  return (
    <Box>
      <PageHeader
        titulo="Lotes"
        subtitulo={
          isLoading
            ? '…'
            : falhouSemDados
              ? undefined
              : filtrando
                ? contagem(total, 'lote encontrado', 'lotes encontrados')
                : contagem(total, 'lote cadastrado', 'lotes cadastrados')
        }
        breadcrumbs={[{ label: 'Suprimentos' }, { label: 'Estoque', href: '/estoque' }, { label: 'Lotes' }]}
        action={<LerQr />}
      />

      <PainelDeConsulta onPesquisar={() => aplicar(vencendo)} onLimpar={limpar}>
        <CamposFiltroLotes
          busca={busca}
          onBusca={setBusca}
          status={status}
          onStatus={setStatus}
          vencendo={vencendo}
          onVencendo={alternarVencendo}
        />
      </PainelDeConsulta>

      {isError && (
        <Alert severity="error" sx={{ mb: 2 }}>
          {mensagemDeErroAoCarregar(error, 'Não foi possível carregar os lotes.')}
        </Alert>
      )}

      {!falhouSemDados && (
        <Card>
          {isLoading ? (
            <Skeleton variant="rounded" height={320} sx={{ m: 2 }} />
          ) : lotes.length === 0 ? (
            <EmptyState
              Icone={WarehouseIcon}
              titulo={filtrando ? 'Nenhum lote encontrado com os filtros' : 'Nenhum lote cadastrado'}
              descricao={
                filtrando
                  ? 'Tente ajustar os filtros de busca.'
                  : 'Os lotes nascem das entradas de notas fiscais e das ordens de produção concluídas.'
              }
            />
          ) : (
            <Box sx={{ opacity: isPlaceholderData ? 0.6 : 1, transition: 'opacity 150ms' }}>
              <ResumoDaTabela
                exibidas={tabela.linhas.length}
                naPagina={lotes.length}
                filtrando={tabela.controle.filtrando}
                onLimpar={tabela.controle.limparFiltros}
              />
              <Box sx={{ px: 2, py: 1 }}>
                <ImprimirEtiquetas lotes={tabela.linhas.filter((l) => selecao.marcada(l.id))} />
              </Box>
              <TabelaLotes lotes={tabela.linhas} coluna="material" controle={tabela.controle} selecao={selecao} />
              <PaginacaoTabela
                total={total}
                pagina={pagina}
                tamanho={tamanho}
                onPagina={(nova) => url.atualizar({ pagina: nova })}
                onTamanho={(novo) => url.atualizar({ tamanho: novo, pagina: undefined })}
              />
            </Box>
          )}
        </Card>
      )}
    </Box>
  )
}
