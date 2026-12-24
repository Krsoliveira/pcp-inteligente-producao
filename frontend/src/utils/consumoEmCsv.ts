import type { LinhaDeConsumoDeOrdem } from '../types'
import { colunasEmCsv, type ColunaDeExportacao } from './colunasDeExportacao'
import { formatarCodigoMaterial, formatarData } from './formatacao'

/** Consumido sem estar planejado não tem percentual, mas é um desvio: a coluna diz isso, como na tela. */
const percentual = (l: LinhaDeConsumoDeOrdem) => l.desvioPercentual ?? (l.desvio ? 'Não planejado' : null)

/** A unidade fica numa coluna própria para os números poderem ser somados. */
export const COLUNAS_DO_CONSUMO: ColunaDeExportacao<LinhaDeConsumoDeOrdem>[] = [
  { chave: 'ordem', rotulo: 'Ordem', valor: (l) => l.ordemCodigo },
  { chave: 'fimPlanejado', rotulo: 'Fim planejado', valor: (l) => formatarData(l.fimPlanejado) },
  { chave: 'produtoCodigo', rotulo: 'Código do produto', valor: (l) => formatarCodigoMaterial(l.produtoCodigo) },
  { chave: 'produto', rotulo: 'Produto', valor: (l) => l.produtoDescricao },
  {
    chave: 'componenteCodigo',
    rotulo: 'Código do componente',
    valor: (l) => formatarCodigoMaterial(l.componenteCodigo),
  },
  { chave: 'componente', rotulo: 'Componente', valor: (l) => l.componenteDescricao },
  { chave: 'unidade', rotulo: 'Unidade', valor: (l) => l.unidadeDeMedida },
  { chave: 'planejado', rotulo: 'Planejado', valor: (l) => l.quantidadePlanejada, numerica: true },
  { chave: 'consumido', rotulo: 'Consumido', valor: (l) => l.quantidadeConsumida, numerica: true },
  { chave: 'desvio', rotulo: 'Desvio', valor: (l) => l.desvio, numerica: true },
  { chave: 'desvioPercentual', rotulo: 'Desvio (%)', valor: percentual, numerica: true },
]

export const consumoEmCsv = (linhas: LinhaDeConsumoDeOrdem[]): string => colunasEmCsv(COLUNAS_DO_CONSUMO, linhas)
