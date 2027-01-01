import { useState } from 'react'
import Alert from '@mui/material/Alert'
import Box from '@mui/material/Box'
import Card from '@mui/material/Card'
import Skeleton from '@mui/material/Skeleton'
import WarehouseIcon from '@mui/icons-material/WarehouseOutlined'
import { pesquisarEstoque } from '../api/estoque'
import { AlertaDeEstoque } from '../components/suprimentos/AlertaDeEstoque'
import { CamposFiltroEstoque, TIPOS_DE_ESTOQUE_VALIDOS } from '../components/suprimentos/CamposFiltroEstoque'
import { ExportarEstoque } from '../components/suprimentos/ExportarEstoque'
import { EstoqueTable, colunasDeEstoque } from '../components/suprimentos/EstoqueTable'
import { PainelDeConsulta } from '../components/consulta/PainelDeConsulta'
import { ResumoDaTabela, descreverFiltros, useTabelaInterativa } from '../components/consulta/TabelaInterativa'
import { PageHeader } from '../components/PageHeader'
import { PaginacaoTabela } from '../components/PaginacaoTabela'
import { EmptyState } from '../components/EmptyState'
import { useParametrosDaUrl } from '../hooks/useParametrosDaUrl'
import { usePesquisaPaginada } from '../hooks/usePesquisaPaginada'
import { mensagemDeErroAoCarregar } from '../utils/mensagensDeErro'
import { type TipoMaterial } from '../types'
import { contagem } from '../utils/formatacao'
import { useSincronizarAoMudar } from '../hooks/useSincronizarAoMudar'

/** Estoque, segunda etapa: o resultado da consulta, paginado no servidor, com filtro e ordenação por coluna na página. */
export function EstoqueResultadosPage() {
  const url = useParametrosDaUrl()
  const buscaAplicada = url.texto('busca')
  const tipoBruto = url.texto('tipo') as TipoMaterial
  const tipoAplicado = TIPOS_DE_ESTOQUE_VALIDOS.includes(tipoBruto) ? tipoBruto : undefined
  const saldoAplicado = url.texto('somenteComSaldo') === 'true'
  const minimoAplicado = url.texto('abaixoDoMinimo') === 'true'

  const [busca, setBusca] = useState(buscaAplicada)
  const [tipo, setTipo] = useState<TipoMaterial | 'TODOS'>(tipoAplicado ?? 'TODOS')
  const [somenteComSaldo, setSomenteComSaldo] = useState(saldoAplicado)
  const [abaixoDoMinimo, setAbaixoDoMinimo] = useState(minimoAplicado)
  useSincronizarAoMudar([buscaAplicada, tipoAplicado, saldoAplicado, minimoAplicado], () => {
    setBusca(buscaAplicada)
    setTipo(tipoAplicado ?? 'TODOS')
    setSomenteComSaldo(saldoAplicado)
    setAbaixoDoMinimo(minimoAplicado)
  })

  const filtro = {
    busca: buscaAplicada || undefined,
    tipo: tipoAplicado,
    somenteComSaldo: saldoAplicado || undefined,
    abaixoDoMinimo: minimoAplicado || undefined,
  }
  const {
    itens: posicoes,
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
    chave: ['estoque', 'pesquisa', buscaAplicada, tipoAplicado, saldoAplicado, minimoAplicado],
    consultar: ({ pagina, tamanho }) => pesquisarEstoque({ ...filtro, pagina, tamanho }),
  })
  const tabela = useTabelaInterativa(posicoes, colunasDeEstoque)
  const filtrando = buscaAplicada !== '' || tipoAplicado !== undefined || saldoAplicado || minimoAplicado

  const aplicar = ({ comSaldo = somenteComSaldo, abaixo = abaixoDoMinimo } = {}) =>
    url.atualizar({
      busca: busca.trim(),
      tipo: tipo === 'TODOS' ? undefined : tipo,
      somenteComSaldo: comSaldo ? 'true' : undefined,
      abaixoDoMinimo: abaixo ? 'true' : undefined,
      pagina: undefined,
    })
  const pesquisar = () => aplicar()
  // Os interruptores aplicam na hora, com o que já estiver digitado, como se apertasse Pesquisar.
  const alternarSaldo = (comSaldo: boolean) => {
    setSomenteComSaldo(comSaldo)
    aplicar({ comSaldo })
  }
  const alternarMinimo = (abaixo: boolean) => {
    setAbaixoDoMinimo(abaixo)
    aplicar({ abaixo })
  }
  const limpar = () => {
    setBusca('')
    setTipo('TODOS')
    setSomenteComSaldo(false)
    setAbaixoDoMinimo(false)
    url.atualizar({
      busca: undefined,
      tipo: undefined,
      somenteComSaldo: undefined,
      abaixoDoMinimo: undefined,
      pagina: undefined,
    })
  }

  return (
    <Box>
      <PageHeader
        titulo="Estoque"
        subtitulo={
          isLoading
            ? '…'
            : falhouSemDados
              ? undefined
              : `${filtrando ? contagem(total, 'material encontrado', 'materiais encontrados') : contagem(total, 'material', 'materiais')} · saldo calculado a partir dos lotes`
        }
        breadcrumbs={[{ label: 'Suprimentos' }, { label: 'Estoque', href: '/estoque' }, { label: 'Resultados' }]}
        action={
          <ExportarEstoque
            filtro={filtro}
            aplicarColunas={tabela.aplicar}
            filtrosDasColunas={descreverFiltros(tabela.controle)}
            desabilitado={total === 0 || isPlaceholderData}
          />
        }
      />

      <AlertaDeEstoque />

      <PainelDeConsulta onPesquisar={pesquisar} onLimpar={limpar}>
        <CamposFiltroEstoque
          busca={busca}
          onBusca={setBusca}
          tipo={tipo}
          onTipo={setTipo}
          somenteComSaldo={somenteComSaldo}
          onSomenteComSaldo={alternarSaldo}
          abaixoDoMinimo={abaixoDoMinimo}
          onAbaixoDoMinimo={alternarMinimo}
        />
      </PainelDeConsulta>

      {isError && (
        <Alert severity="error" sx={{ mb: 2 }}>
          {mensagemDeErroAoCarregar(error, 'Não foi possível carregar o estoque.')}
        </Alert>
      )}

      {!falhouSemDados && (
        <Card>
          {isLoading ? (
            <Skeleton variant="rounded" height={320} sx={{ m: 2 }} />
          ) : posicoes.length === 0 ? (
            <EmptyState
              Icone={WarehouseIcon}
              titulo={filtrando ? 'Nenhum material encontrado com os filtros' : 'Nenhum material cadastrado'}
              descricao={
                filtrando
                  ? 'Tente ajustar os filtros de busca.'
                  : 'O estoque nasce das entradas de notas fiscais e das ordens de produção concluídas.'
              }
            />
          ) : (
            <Box sx={{ opacity: isPlaceholderData ? 0.6 : 1, transition: 'opacity 150ms' }}>
              <ResumoDaTabela
                exibidas={tabela.linhas.length}
                naPagina={posicoes.length}
                filtrando={tabela.controle.filtrando}
                onLimpar={tabela.controle.limparFiltros}
              />
              <EstoqueTable posicoes={tabela.linhas} controle={tabela.controle} />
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
