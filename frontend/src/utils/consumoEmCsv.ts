import type { LinhaDeConsumoDeOrdem } from '../types'
import { montarCsv } from './csv'
import { formatarCodigoMaterial, formatarData } from './formatacao'

const CABECALHO = [
  'Ordem', 'Fim planejado', 'Código do produto', 'Produto', 'Código do componente', 'Componente',
  'Unidade', 'Planejado', 'Consumido', 'Desvio', 'Desvio (%)',
]

/** Consumido sem estar planejado não tem percentual, mas é um desvio: a coluna diz isso, como na tela. */
const percentual = (l: LinhaDeConsumoDeOrdem) => l.desvioPercentual ?? (l.desvio ? 'Não planejado' : null)

/** O relatório de consumo de ordens em CSV, com a unidade numa coluna própria para os números poderem ser somados. */
export const consumoEmCsv = (linhas: LinhaDeConsumoDeOrdem[]): string =>
  montarCsv(CABECALHO, linhas.map((l) => [
    l.ordemCodigo, formatarData(l.fimPlanejado),
    formatarCodigoMaterial(l.produtoCodigo), l.produtoDescricao,
    formatarCodigoMaterial(l.componenteCodigo), l.componenteDescricao,
    l.unidadeDeMedida, l.quantidadePlanejada, l.quantidadeConsumida, l.desvio, percentual(l),
  ]))
