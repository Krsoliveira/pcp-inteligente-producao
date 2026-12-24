import Alert from '@mui/material/Alert'
import Box from '@mui/material/Box'
import SwapHorizIcon from '@mui/icons-material/SwapHoriz'
import AddIcon from '@mui/icons-material/Add'
import CloseIcon from '@mui/icons-material/Close'
import Button from '@mui/material/Button'
import Card from '@mui/material/Card'
import Chip from '@mui/material/Chip'
import { alpha } from '@mui/material/styles'
import IconButton from '@mui/material/IconButton'
import MenuItem from '@mui/material/MenuItem'
import Skeleton from '@mui/material/Skeleton'
import Table from '@mui/material/Table'
import TableBody from '@mui/material/TableBody'
import TableCell from '@mui/material/TableCell'
import TableContainer from '@mui/material/TableContainer'
import TableHead from '@mui/material/TableHead'
import TableRow from '@mui/material/TableRow'
import TextField from '@mui/material/TextField'
import Tooltip from '@mui/material/Tooltip'
import Typography from '@mui/material/Typography'
import { keepPreviousData, useQueries, useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { compararListasTecnicas, listarListasTecnicas } from '../api/listasTecnicas'
import { listarMateriais } from '../api/materiais'
import { ComparacaoDeVariasVersoes } from '../components/listas/ComparacaoDeVariasVersoes'
import { COR_DA_SITUACAO, contagem, linhasDa, type Situacao } from '../components/listas/situacaoDoComponente'
import { PageHeader } from '../components/PageHeader'
import { StatusListaBadge } from '../components/StatusBadge'
import { useParametrosDaUrl } from '../hooks/useParametrosDaUrl'
import { formatarCodigoMaterial, formatarQuantidade } from '../utils/formatacao'
import { mensagemDeErroDaApi } from '../utils/mensagensDeErro'

const ROTULO: Record<Situacao, string> = {
  alterado: 'Alterado',
  adicionado: 'Adicionado em B',
  removido: 'Removido em B',
  igual: 'Igual',
}

/** Cada versão além da primeira é uma consulta e uma coluna: cinco ainda cabem na tela. */
const MAXIMO_DE_VERSOES = 5
const LETRAS = ['A', 'B', 'C', 'D', 'E']

/**
 * Comparação de duas versões da mesma lista técnica (ADR-0019): o que foi adicionado, removido ou
 * alterado de A para B. As versões vêm na URL (?a=&b=) e podem ser trocadas na própria tela. Com mais
 * versões (?mais=id,id), cada uma é comparada com A, a referência (#231).
 */
export function ListaTecnicaComparacaoPage() {
  const url = useParametrosDaUrl()
  const a = url.texto('a')
  const b = url.texto('b')
  const mais = [...new Set(url.texto('mais').split(','))]
    .filter((id) => id && id !== a && id !== b)
    .slice(0, MAXIMO_DE_VERSOES - 2)
  const escolhidas = [a, b, ...mais]
  const varias = mais.length > 0

  const comparacaoQuery = useQuery({
    queryKey: ['listas-tecnicas', 'comparacao', a, b],
    queryFn: () => compararListasTecnicas(a, b),
    enabled: !!a && !!b,
    retry: false,
    placeholderData: keepPreviousData,
  })
  const extras = useQueries({
    queries: mais.map((id) => ({
      queryKey: ['listas-tecnicas', 'comparacao', a, id],
      queryFn: () => compararListasTecnicas(a, id),
      enabled: !!a && !!b,
      retry: false,
    })),
  })
  const { data: materiais = [] } = useQuery({ queryKey: ['materiais'], queryFn: listarMateriais })
  const materialPorId = new Map(materiais.map((m) => [m.id, m]))
  const comparacao = comparacaoQuery.data
  // A comparação anterior, exibida enquanto a nova carrega, pode ter outra referência: não entra junto das demais.
  const comparacaoAtual = comparacaoQuery.isPlaceholderData || comparacaoQuery.isError ? undefined : comparacao
  const prontas = [comparacaoAtual, ...extras.map((e) => e.data)].filter((c) => c !== undefined)

  // O produto da última comparação que deu certo: mantém os seletores na tela mesmo se a próxima falhar.
  const [materialId, setMaterialId] = useState<string>()
  const materialComparado = (comparacao ?? prontas[0])?.versaoA.materialId
  if (materialComparado && materialComparado !== materialId) setMaterialId(materialComparado)
  const { data: versoes = [] } = useQuery({
    queryKey: ['listas-tecnicas', 'versoes', materialId],
    queryFn: () => listarListasTecnicas(materialId!),
    enabled: !!materialId,
  })

  const material = materialId ? materialPorId.get(materialId) : undefined
  const codigo = material ? formatarCodigoMaterial(material.codigo) : '—'

  const rotuloDaVersao = (id: string) => versoes.find((v) => v.id === id)?.versao ?? LETRAS[escolhidas.indexOf(id)]
  const proximaLivre = versoes.find((v) => !escolhidas.includes(v.id))

  const mostrar = ([novaA, novaB, ...outras]: string[]) => url.atualizar({ a: novaA, b: novaB, mais: outras.join(',') })
  // Escolher uma versão que já está na tela troca as duas de lugar (com duas, v2 → v1 vira v1 → v2).
  const escolher = (posicao: number, id: string) =>
    mostrar(escolhidas.map((atual, i) => (i === posicao ? id : atual === id ? escolhidas[posicao] : atual)))

  const seletor = (posicao: number) => (
    <TextField
      select
      size="small"
      label={`Versão ${LETRAS[posicao]}`}
      value={versoes.some((v) => v.id === escolhidas[posicao]) ? escolhidas[posicao] : ''}
      onChange={(e) => escolher(posicao, e.target.value)}
      sx={{ minWidth: varias ? 120 : 200 }}
    >
      {versoes.map((v) => (
        <MenuItem key={v.id} value={v.id}>
          {v.versao}
        </MenuItem>
      ))}
    </TextField>
  )

  return (
    <Box>
      <PageHeader
        titulo="Comparar versões"
        subtitulo={material ? `${codigo} — ${material.descricao}` : 'Escolha duas versões da mesma lista técnica'}
        breadcrumbs={[
          { label: 'Cadastros' },
          { label: 'Listas técnicas', href: '/listas-tecnicas' },
          { label: 'Comparar' },
        ]}
      />

      {(!a || !b) && <Alert severity="info">Abra uma lista técnica e use "Comparar" em uma das outras versões.</Alert>}

      {materialId && (
        <Box sx={{ display: 'flex', gap: 2, flexWrap: 'wrap', alignItems: 'center', mb: 2 }}>
          {seletor(0)}
          <Tooltip title="Inverter versões">
            <IconButton aria-label="Inverter versões" size="small" onClick={() => escolher(0, b)}>
              <SwapHorizIcon fontSize="small" />
            </IconButton>
          </Tooltip>
          {seletor(1)}
          {mais.map((id, i) => (
            <Box key={id} sx={{ display: 'flex', alignItems: 'center' }}>
              {seletor(i + 2)}
              <Tooltip title="Tirar da comparação">
                <IconButton
                  aria-label={`Tirar a versão ${rotuloDaVersao(id)} da comparação`}
                  size="small"
                  onClick={() => mostrar(escolhidas.filter((v) => v !== id))}
                >
                  <CloseIcon fontSize="small" />
                </IconButton>
              </Tooltip>
            </Box>
          ))}
          {proximaLivre && escolhidas.length < MAXIMO_DE_VERSOES && (
            <Button size="small" startIcon={<AddIcon />} onClick={() => mostrar([...escolhidas, proximaLivre.id])}>
              Adicionar versão
            </Button>
          )}
          {!varias && comparacao && !comparacaoQuery.isError && (
            <>
              <StatusListaBadge status={comparacao.versaoA.status} />
              <StatusListaBadge status={comparacao.versaoB.status} />
            </>
          )}
        </Box>
      )}

      {(varias
        ? prontas.length === 0 && (comparacaoQuery.isFetching || extras.some((e) => e.isLoading))
        : comparacaoQuery.isLoading) && <Skeleton variant="rounded" height={240} />}
      {comparacaoQuery.isError && (
        <Alert severity="error">
          {mensagemDeErroDaApi(comparacaoQuery.error, 'Não foi possível comparar as versões.')}
        </Alert>
      )}

      {extras.map(
        (e, i) =>
          e.isError && (
            <Alert key={mais[i]} severity="error" sx={{ mt: 1 }}>
              Versão {rotuloDaVersao(mais[i])}: {mensagemDeErroDaApi(e.error, 'não foi possível comparar.')}
            </Alert>
          ),
      )}

      {varias && prontas.length > 0 && (
        <Box sx={{ mt: prontas.length < escolhidas.length - 1 ? 2 : 0 }}>
          <ComparacaoDeVariasVersoes comparacoes={prontas} materialPorId={materialPorId} />
        </Box>
      )}

      {!varias && comparacao && !comparacaoQuery.isError && (
        <>
          <Box sx={{ display: 'flex', gap: 1, flexWrap: 'wrap', mb: 2 }}>
            <Chip size="small" label={contagem(comparacao.alterados.length, 'alterado', 'alterados')} />
            <Chip size="small" label={contagem(comparacao.adicionados.length, 'adicionado', 'adicionados')} />
            <Chip size="small" label={contagem(comparacao.removidos.length, 'removido', 'removidos')} />
            <Chip size="small" label={contagem(comparacao.iguais.length, 'igual', 'iguais')} />
          </Box>

          {comparacao.versaoA.quantidadeBase !== comparacao.versaoB.quantidadeBase && (
            <Alert severity="info" sx={{ mb: 2 }}>
              As versões usam bases diferentes: a {comparacao.versaoA.versao} vale para{' '}
              {formatarQuantidade(comparacao.versaoA.quantidadeBase)} e a {comparacao.versaoB.versao} para{' '}
              {formatarQuantidade(comparacao.versaoB.quantidadeBase)}. A comparação é por unidade produzida; as
              quantidades abaixo são as de cada versão.
            </Alert>
          )}

          {!comparacao.temDiferencas && (
            <Alert severity="success" sx={{ mb: 2 }}>
              As versões {comparacao.versaoA.versao} e {comparacao.versaoB.versao} têm os mesmos componentes e
              quantidades.
            </Alert>
          )}

          <Card>
            <TableContainer>
              <Table size="small">
                <TableHead>
                  <TableRow>
                    <TableCell>Situação</TableCell>
                    <TableCell>Código</TableCell>
                    <TableCell>Descrição</TableCell>
                    <TableCell align="right">Versão {comparacao.versaoA.versao}</TableCell>
                    <TableCell align="right">Versão {comparacao.versaoB.versao}</TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {linhasDa(comparacao).map(({ situacao, item }) => {
                    const componente = materialPorId.get(item.materialComponenteId)
                    const cor = COR_DA_SITUACAO[situacao]
                    return (
                      <TableRow key={`${situacao}-${item.materialComponenteId}`} hover>
                        <TableCell>
                          <Chip
                            label={ROTULO[situacao]}
                            size="small"
                            sx={(t) => ({
                              bgcolor: alpha(cor(t.palette), 0.08),
                              color: cor(t.palette),
                              fontWeight: 600,
                              fontSize: '0.7rem',
                              border: 'none',
                            })}
                          />
                        </TableCell>
                        <TableCell>
                          <Typography variant="body2" noWrap sx={{ fontWeight: 600, fontFamily: 'monospace' }}>
                            {componente ? formatarCodigoMaterial(componente.codigo) : '—'}
                          </Typography>
                        </TableCell>
                        <TableCell>
                          {componente?.descricao ?? `${item.materialComponenteId.substring(0, 8)}…`}
                        </TableCell>
                        <TableCell align="right">
                          {item.quantidadeA === null
                            ? '—'
                            : formatarQuantidade(item.quantidadeA, item.unidadeA ?? undefined)}
                        </TableCell>
                        <TableCell align="right">
                          {item.quantidadeB === null
                            ? '—'
                            : formatarQuantidade(item.quantidadeB, item.unidadeB ?? undefined)}
                        </TableCell>
                      </TableRow>
                    )
                  })}
                </TableBody>
              </Table>
            </TableContainer>
          </Card>
        </>
      )}
    </Box>
  )
}
