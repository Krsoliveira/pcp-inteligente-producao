import Alert from '@mui/material/Alert'
import Box from '@mui/material/Box'
import Card from '@mui/material/Card'
import Chip from '@mui/material/Chip'
import Table from '@mui/material/Table'
import TableBody from '@mui/material/TableBody'
import TableCell from '@mui/material/TableCell'
import TableContainer from '@mui/material/TableContainer'
import TableHead from '@mui/material/TableHead'
import TableRow from '@mui/material/TableRow'
import Typography from '@mui/material/Typography'
import { alpha } from '@mui/material/styles'
import type { ComparacaoDeVersoes, Material, VersaoResumo } from '../../types'
import { formatarCodigoMaterial, formatarQuantidade } from '../../utils/formatacao'
import { StatusListaBadge } from '../StatusBadge'
import { COR_DA_SITUACAO, contagem, linhasDa, type Situacao } from './situacaoDoComponente'

interface Props {
  /** Cada versão comparada com a mesma referência (a versão A de todas); ao menos uma. */
  comparacoes: ComparacaoDeVersoes[]
  materialPorId: Map<string, Material>
}

interface Celula {
  situacao: Situacao
  quantidade: number | null
  unidade: string | null
}
interface Linha {
  componenteId: string
  referencia: Omit<Celula, 'situacao'>
  celulas: Map<string, Celula>
  mudou: boolean
}

const ROTULO: Record<Exclude<Situacao, 'igual'>, string> = {
  alterado: 'Alterado',
  adicionado: 'Adicionado',
  removido: 'Removido',
}

/** Uma linha por componente presente em alguma versão, com as que mudam primeiro. */
function montarLinhas(comparacoes: ComparacaoDeVersoes[]): Linha[] {
  const porComponente = new Map<string, Linha>()
  for (const comparacao of comparacoes) {
    for (const { situacao, item } of linhasDa(comparacao)) {
      const linha = porComponente.get(item.materialComponenteId) ?? {
        componenteId: item.materialComponenteId,
        referencia: { quantidade: item.quantidadeA, unidade: item.unidadeA },
        celulas: new Map<string, Celula>(),
        mudou: false,
      }
      linha.celulas.set(comparacao.versaoB.id, { situacao, quantidade: item.quantidadeB, unidade: item.unidadeB })
      linha.mudou ||= situacao !== 'igual'
      porComponente.set(item.materialComponenteId, linha)
    }
  }
  const linhas = [...porComponente.values()]
  return [...linhas.filter((l) => l.mudou), ...linhas.filter((l) => !l.mudou)]
}

const quantidade = (valor?: Omit<Celula, 'situacao'>) =>
  valor?.quantidade == null ? '—' : formatarQuantidade(valor.quantidade, valor.unidade ?? undefined)

function CabecalhoDaVersao({ versao, referencia = false }: { versao: VersaoResumo; referencia?: boolean }) {
  return (
    <TableCell align="right" sx={{ whiteSpace: 'nowrap' }}>
      <Box sx={{ mb: 0.5 }}>
        Versão {versao.versao}
        {referencia && ' (referência)'}
      </Box>
      <StatusListaBadge status={versao.status} />
    </TableCell>
  )
}

/** Três ou mais versões da mesma lista, lado a lado: as diferenças são sempre em relação à primeira (#231). */
export function ComparacaoDeVariasVersoes({ comparacoes, materialPorId }: Props) {
  const referencia = comparacoes[0].versaoA
  const versoes = [referencia, ...comparacoes.map((c) => c.versaoB)]
  const linhas = montarLinhas(comparacoes)
  const mudam = linhas.filter((l) => l.mudou).length
  const basesDiferentes = versoes.some((v) => v.quantidadeBase !== referencia.quantidadeBase)

  return (
    <>
      <Box sx={{ display: 'flex', gap: 1, flexWrap: 'wrap', mb: 2 }}>
        <Chip size="small" label={contagem(mudam, 'componente muda', 'componentes mudam')} />
        <Chip size="small" label={contagem(linhas.length - mudam, 'igual em todas', 'iguais em todas')} />
      </Box>

      {basesDiferentes && (
        <Alert severity="info" sx={{ mb: 2 }}>
          As versões usam bases diferentes:{' '}
          {versoes.map((v) => `${v.versao} vale para ${formatarQuantidade(v.quantidadeBase)}`).join(', ')}. A comparação
          é por unidade produzida; as quantidades abaixo são as de cada versão.
        </Alert>
      )}

      {mudam === 0 && (
        <Alert severity="success" sx={{ mb: 2 }}>
          As versões {versoes.map((v) => v.versao).join(', ')} têm os mesmos componentes e quantidades.
        </Alert>
      )}

      <Card>
        <TableContainer>
          <Table size="small">
            <TableHead>
              <TableRow>
                <TableCell>Código</TableCell>
                <TableCell>Descrição</TableCell>
                <CabecalhoDaVersao versao={referencia} referencia />
                {comparacoes.map((c) => (
                  <CabecalhoDaVersao key={c.versaoB.id} versao={c.versaoB} />
                ))}
              </TableRow>
            </TableHead>
            <TableBody>
              {linhas.map((linha) => {
                const componente = materialPorId.get(linha.componenteId)
                return (
                  <TableRow key={linha.componenteId} hover>
                    <TableCell>
                      <Typography variant="body2" noWrap sx={{ fontWeight: 600, fontFamily: 'monospace' }}>
                        {componente ? formatarCodigoMaterial(componente.codigo) : '—'}
                      </Typography>
                    </TableCell>
                    <TableCell>{componente?.descricao ?? `${linha.componenteId.substring(0, 8)}…`}</TableCell>
                    <TableCell align="right">{quantidade(linha.referencia)}</TableCell>
                    {comparacoes.map(({ versaoB }) => {
                      const celula = linha.celulas.get(versaoB.id)
                      if (!celula || celula.situacao === 'igual') {
                        return (
                          <TableCell key={versaoB.id} align="right">
                            {quantidade(celula)}
                          </TableCell>
                        )
                      }
                      const cor = COR_DA_SITUACAO[celula.situacao]
                      return (
                        <TableCell
                          key={versaoB.id}
                          align="right"
                          sx={(t) => ({ bgcolor: alpha(cor(t.palette), 0.08) })}
                        >
                          {quantidade(celula)}
                          <Typography
                            component="div"
                            variant="caption"
                            sx={(t) => ({ color: cor(t.palette), fontWeight: 600 })}
                          >
                            {ROTULO[celula.situacao]}
                          </Typography>
                        </TableCell>
                      )
                    })}
                  </TableRow>
                )
              })}
            </TableBody>
          </Table>
        </TableContainer>
      </Card>
    </>
  )
}
