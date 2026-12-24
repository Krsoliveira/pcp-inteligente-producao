import { useState } from 'react'
import { Link as RouterLink } from 'react-router-dom'
import Alert from '@mui/material/Alert'
import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import Card from '@mui/material/Card'
import Link from '@mui/material/Link'
import Skeleton from '@mui/material/Skeleton'
import Stack from '@mui/material/Stack'
import Table from '@mui/material/Table'
import TableBody from '@mui/material/TableBody'
import TableCell from '@mui/material/TableCell'
import TableContainer from '@mui/material/TableContainer'
import TableHead from '@mui/material/TableHead'
import TableRow from '@mui/material/TableRow'
import TextField from '@mui/material/TextField'
import Tooltip from '@mui/material/Tooltip'
import Typography from '@mui/material/Typography'
import AssessmentIcon from '@mui/icons-material/AssessmentOutlined'
import DownloadIcon from '@mui/icons-material/FileDownloadOutlined'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { consultarConsumoDeOrdens } from '../api/relatorios'
import { EmptyState } from '../components/EmptyState'
import { PageHeader } from '../components/PageHeader'
import { PaginacaoTabela } from '../components/PaginacaoTabela'
import { PainelDeConsulta } from '../components/consulta/PainelDeConsulta'
import { CamposDePeriodo, ehDataIso, periodoInvertido } from '../components/consulta/CamposDePeriodo'
import { ExportarPdf } from '../components/consulta/ExportarPdf'
import {
  CelulaDeCabecalho,
  ResumoDaTabela,
  descreverFiltros,
  useTabelaInterativa,
  type Coluna,
} from '../components/consulta/TabelaInterativa'
import { usePaginacaoLocal } from '../hooks/usePaginacaoLocal'
import { useParametrosDaUrl } from '../hooks/useParametrosDaUrl'
import { usePermissoes } from '../hooks/usePermissoes'
import { formatarCodigoMaterial, formatarData, formatarQuantidade } from '../utils/formatacao'
import { mensagemDeErroAoCarregar, mensagemDeErroDaApi } from '../utils/mensagensDeErro'
import { COLUNAS_DO_CONSUMO, consumoEmCsv } from '../utils/consumoEmCsv'
import { baixarCsv } from '../utils/csv'
import { corDoDesvio, tamanhoDoDesvio, textoDoPercentual } from '../utils/desvio'
import { formatarPercentual, lerPercentual } from '../utils/percentual'
import type { LinhaDeConsumoDeOrdem } from '../types'
import { useSincronizarAoMudar } from '../hooks/useSincronizarAoMudar'

/** Mesmo limite do servidor (366 dias, inclusive); checar aqui evita ir ao servidor só para ouvir 422. */
const MAXIMO_DE_DIAS = 366
const DIA_EM_MS = 24 * 60 * 60 * 1000

export const periodoLongoDemais = (de: string, ate: string) =>
  ehDataIso(de) && ehDataIso(ate) && (Date.parse(ate) - Date.parse(de)) / DIA_EM_MS >= MAXIMO_DE_DIAS

const colunas: Coluna<LinhaDeConsumoDeOrdem>[] = [
  { chave: 'ordem', rotulo: 'Ordem', valor: (l) => l.ordemCodigo },
  { chave: 'fim', rotulo: 'Fim planejado', valor: (l) => l.fimPlanejado, texto: (l) => formatarData(l.fimPlanejado) },
  {
    chave: 'produto',
    rotulo: 'Produto',
    valor: (l) => l.produtoDescricao,
    texto: (l) => `${formatarCodigoMaterial(l.produtoCodigo)} ${l.produtoDescricao}`,
  },
  {
    chave: 'componente',
    rotulo: 'Componente',
    valor: (l) => l.componenteCodigo,
    texto: (l) => formatarCodigoMaterial(l.componenteCodigo),
  },
  { chave: 'descricao', rotulo: 'Descrição', valor: (l) => l.componenteDescricao },
  {
    chave: 'planejado',
    rotulo: 'Planejado',
    valor: (l) => l.quantidadePlanejada,
    texto: (l) => formatarQuantidade(l.quantidadePlanejada, l.unidadeDeMedida),
  },
  {
    chave: 'consumido',
    rotulo: 'Consumido',
    valor: (l) => l.quantidadeConsumida,
    texto: (l) => formatarQuantidade(l.quantidadeConsumida, l.unidadeDeMedida),
  },
  {
    chave: 'desvio',
    rotulo: 'Desvio',
    valor: tamanhoDoDesvio,
    texto: (l) => `${formatarQuantidade(l.desvio, l.unidadeDeMedida)} ${textoDoPercentual(l)}`,
  },
]

/**
 * Relatório de consumo de ordens: para as ordens CONCLUÍDAS com fim planejado no período, o consumo total de cada
 * componente (a soma dos lotes). A ordem se repete em cada linha de componente; o detalhe por lote está na ordem.
 */
export function RelatorioConsumoOrdensPage() {
  const url = useParametrosDaUrl()
  const { tem } = usePermissoes()
  const deAplicado = ehDataIso(url.texto('de')) ? url.texto('de') : ''
  const ateAplicado = ehDataIso(url.texto('ate')) ? url.texto('ate') : ''
  const minimoDaUrl = lerPercentual(url.texto('desvioMinimo'))
  const minimoAplicado = minimoDaUrl === null || Number.isNaN(minimoDaUrl) ? undefined : minimoDaUrl
  const textoDoMinimo = minimoAplicado === undefined ? '' : String(minimoAplicado).replace('.', ',')
  const periodoCompleto = deAplicado !== '' && ateAplicado !== ''
  const periodoValido =
    periodoCompleto && !periodoInvertido(deAplicado, ateAplicado) && !periodoLongoDemais(deAplicado, ateAplicado)

  // Os campos editam um rascunho; o relatório só muda ao clicar em Pesquisar.
  const [de, setDe] = useState(deAplicado)
  const [ate, setAte] = useState(ateAplicado)
  const [minimo, setMinimo] = useState(textoDoMinimo)
  useSincronizarAoMudar([deAplicado, ateAplicado, textoDoMinimo], () => {
    setDe(deAplicado)
    setAte(ateAplicado)
    setMinimo(textoDoMinimo)
  })

  const { data, isLoading, isError, error, isPlaceholderData } = useQuery({
    queryKey: ['relatorios', 'consumo-de-ordens', deAplicado, ateAplicado, minimoAplicado],
    queryFn: () => consultarConsumoDeOrdens(deAplicado, ateAplicado, minimoAplicado),
    enabled: periodoValido,
    placeholderData: keepPreviousData,
  })
  const linhas = data?.linhas ?? []
  const falhouSemDados = isError && !data
  const tabela = useTabelaInterativa(linhas, colunas)
  // Ordena e filtra o relatório inteiro e só então divide: desenhar milhares de linhas de uma vez trava a tela.
  const paginacao = usePaginacaoLocal(tabela.linhas)
  const { filtros, chaveOrdenada, crescente } = tabela.controle
  useSincronizarAoMudar([deAplicado, ateAplicado, minimoAplicado, filtros, chaveOrdenada, crescente], () =>
    paginacao.setPagina(0),
  )

  const mensagemDoRascunho = periodoInvertido(de, ate)
    ? 'O fim do período não pode ser anterior ao início.'
    : periodoLongoDemais(de, ate)
      ? `O período pode ter no máximo ${MAXIMO_DE_DIAS} dias.`
      : null
  const minimoDigitado = lerPercentual(minimo)
  const minimoInvalido = Number.isNaN(minimoDigitado)
  const pesquisar = () => {
    if (!de || !ate || mensagemDoRascunho || minimoInvalido) return
    url.atualizar({ de, ate, desvioMinimo: minimoDigitado })
  }
  const limpar = () => {
    setDe('')
    setAte('')
    setMinimo('')
    url.atualizar({ de: undefined, ate: undefined, desvioMinimo: undefined })
  }

  // Enquanto um período novo carrega, a tela ainda mostra as linhas do anterior: o arquivo sairia com o nome errado.
  const podeExportar = periodoValido && !isPlaceholderData && tabela.linhas.length > 0
  const nomeDoArquivo = `consumo-de-ordens_${deAplicado}_${ateAplicado}`
  const exportar = () => baixarCsv(`${nomeDoArquivo}.csv`, consumoEmCsv(tabela.linhas))
  const filtrosDoPdf = [
    `Fim planejado de ${formatarData(deAplicado)} a ${formatarData(ateAplicado)}`,
    ...(minimoAplicado === undefined ? [] : [`Desvio mínimo de ${formatarPercentual(minimoAplicado)}`]),
    ...descreverFiltros(tabela.controle),
  ]

  return (
    <Box>
      <PageHeader
        titulo="Consumo de ordens"
        subtitulo={
          periodoValido && data
            ? `${data.linhas.length} ${data.linhas.length === 1 ? 'linha' : 'linhas'} de ${data.totalDeOrdens} ${data.totalDeOrdens === 1 ? 'ordem concluída' : 'ordens concluídas'}`
            : 'Consumo total por componente das ordens concluídas no período'
        }
        breadcrumbs={[{ label: 'Relatórios' }, { label: 'Consumo de ordens' }]}
        action={
          <Stack direction="row" useFlexGap spacing={1} sx={{ flexWrap: 'wrap' }}>
            <Button variant="outlined" startIcon={<DownloadIcon />} onClick={exportar} disabled={!podeExportar}>
              Exportar CSV
            </Button>
            <ExportarPdf
              relatorio="CONSUMO_DE_ORDENS"
              titulo="Consumo de ordens"
              nomeDoArquivo={`${nomeDoArquivo}.pdf`}
              colunas={COLUNAS_DO_CONSUMO}
              filtros={filtrosDoPdf}
              obterLinhas={() => tabela.linhas}
              desabilitado={!podeExportar}
              mensagemDeErro={(erro) => mensagemDeErroDaApi(erro, 'Não foi possível gerar o PDF. Tente novamente.')}
            />
          </Stack>
        }
      />

      <PainelDeConsulta titulo="Período e desvio" onPesquisar={pesquisar} onLimpar={limpar}>
        <CamposDePeriodo rotuloDe="Fim planejado de" de={de} onDe={setDe} ate={ate} onAte={setAte} />
        <TextField
          label="Desvio mínimo (%)"
          value={minimo}
          onChange={(e) => setMinimo(e.target.value)}
          error={minimoInvalido}
          helperText={minimoInvalido ? 'Use um número de 0 a 1000, como 7,5.' : 'Para mais ou para menos.'}
          slotProps={{ htmlInput: { inputMode: 'decimal' } }}
          sx={{ width: 200 }}
        />
      </PainelDeConsulta>

      {mensagemDoRascunho && (
        <Alert severity="warning" sx={{ mb: 2 }}>
          {mensagemDoRascunho}
        </Alert>
      )}
      {periodoCompleto && !periodoValido && !mensagemDoRascunho && (
        <Alert severity="warning" sx={{ mb: 2 }}>
          Informe um período válido (até {MAXIMO_DE_DIAS} dias, com o fim depois do início).
        </Alert>
      )}
      {isError && (
        <Alert severity="error" sx={{ mb: 2 }}>
          {mensagemDeErroAoCarregar(error, 'Não foi possível gerar o relatório.')}
        </Alert>
      )}

      {!falhouSemDados && (
        <Card>
          {!periodoValido ? (
            <EmptyState
              Icone={AssessmentIcon}
              titulo="Escolha o período"
              descricao="Informe o início e o fim do período do fim planejado das ordens e clique em Pesquisar."
            />
          ) : isLoading ? (
            <Skeleton variant="rounded" height={320} sx={{ m: 2 }} />
          ) : linhas.length === 0 ? (
            <EmptyState
              Icone={AssessmentIcon}
              titulo={
                minimoAplicado === undefined
                  ? 'Nenhuma ordem concluída neste período'
                  : 'Nenhum desvio deste tamanho no período'
              }
              descricao={
                minimoAplicado === undefined
                  ? 'Só entram ordens concluídas com o fim planejado entre as datas escolhidas.'
                  : `Nenhum consumo ficou ${formatarPercentual(minimoAplicado)} ou mais acima ou abaixo do planejado. Diminua o desvio mínimo ou mude o período.`
              }
            />
          ) : (
            <Box sx={{ opacity: isPlaceholderData ? 0.6 : 1, transition: 'opacity 150ms' }}>
              <ResumoDaTabela
                exibidas={tabela.linhas.length}
                naPagina={linhas.length}
                filtrando={tabela.controle.filtrando}
                onLimpar={tabela.controle.limparFiltros}
                relatorioInteiro
              />
              <TableContainer>
                <Table size="small">
                  <TableHead sx={{ '& th': { whiteSpace: 'nowrap' } }}>
                    <TableRow>
                      <CelulaDeCabecalho chave="ordem" rotulo="Ordem" controle={tabela.controle} />
                      <CelulaDeCabecalho chave="fim" rotulo="Fim planejado" controle={tabela.controle} />
                      <CelulaDeCabecalho chave="produto" rotulo="Produto" controle={tabela.controle} />
                      <CelulaDeCabecalho chave="componente" rotulo="Componente" controle={tabela.controle} />
                      <CelulaDeCabecalho chave="descricao" rotulo="Descrição" controle={tabela.controle} />
                      <CelulaDeCabecalho
                        chave="planejado"
                        rotulo="Planejado"
                        controle={tabela.controle}
                        align="right"
                      />
                      <CelulaDeCabecalho
                        chave="consumido"
                        rotulo="Consumido"
                        controle={tabela.controle}
                        align="right"
                      />
                      <CelulaDeCabecalho chave="desvio" rotulo="Desvio" controle={tabela.controle} align="right" />
                    </TableRow>
                  </TableHead>
                  <TableBody>
                    {paginacao.visiveis.map((l) => (
                      <TableRow key={`${l.ordemId}-${l.componenteCodigo}`} hover>
                        <TableCell>
                          {tem('ORDEM_VISUALIZAR') ? (
                            <Link
                              component={RouterLink}
                              to={`/ordens/${l.ordemId}`}
                              underline="hover"
                              variant="body2"
                              noWrap
                              sx={{ fontWeight: 600 }}
                            >
                              {l.ordemCodigo}
                            </Link>
                          ) : (
                            <Typography variant="body2" noWrap sx={{ fontWeight: 600 }}>
                              {l.ordemCodigo}
                            </Typography>
                          )}
                        </TableCell>
                        <TableCell>
                          <Typography variant="body2" noWrap sx={{ color: 'text.secondary' }}>
                            {formatarData(l.fimPlanejado)}
                          </Typography>
                        </TableCell>
                        <TableCell>
                          <Tooltip title={l.produtoDescricao}>
                            <Typography variant="body2" sx={{ fontFamily: 'monospace' }} noWrap>
                              {formatarCodigoMaterial(l.produtoCodigo)}
                            </Typography>
                          </Tooltip>
                        </TableCell>
                        <TableCell>
                          <Typography variant="body2" sx={{ fontFamily: 'monospace' }} noWrap>
                            {formatarCodigoMaterial(l.componenteCodigo)}
                          </Typography>
                        </TableCell>
                        <TableCell sx={{ minWidth: 160 }}>
                          <Typography variant="body2">{l.componenteDescricao}</Typography>
                        </TableCell>
                        <TableCell align="right">
                          <Typography variant="body2">
                            {formatarQuantidade(l.quantidadePlanejada, l.unidadeDeMedida)}
                          </Typography>
                        </TableCell>
                        <TableCell align="right">
                          <Typography variant="body2" sx={{ fontWeight: 600 }}>
                            {formatarQuantidade(l.quantidadeConsumida, l.unidadeDeMedida)}
                          </Typography>
                        </TableCell>
                        <TableCell align="right">
                          <Typography variant="body2" sx={{ color: corDoDesvio(l.desvio) }}>
                            {formatarQuantidade(l.desvio, l.unidadeDeMedida)}
                          </Typography>
                          {l.desvio ? (
                            <Typography
                              variant="caption"
                              noWrap
                              sx={{ color: corDoDesvio(l.desvio), display: 'block' }}
                            >
                              {textoDoPercentual(l)}
                            </Typography>
                          ) : null}
                        </TableCell>
                      </TableRow>
                    ))}
                  </TableBody>
                </Table>
              </TableContainer>
              <PaginacaoTabela
                total={paginacao.total}
                pagina={paginacao.pagina}
                tamanho={paginacao.tamanho}
                onPagina={paginacao.setPagina}
                onTamanho={paginacao.setTamanho}
              />
              <Typography variant="caption" sx={{ color: 'text.secondary', display: 'block', p: 2 }}>
                Consumo total por componente (a soma dos lotes). Para ver de quais lotes saiu, abra a ordem.
              </Typography>
            </Box>
          )}
        </Card>
      )}
    </Box>
  )
}
