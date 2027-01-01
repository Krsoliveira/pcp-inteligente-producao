import type { LinhaDeConsumoDeOrdem } from '../types'
import { formatarPercentual } from './percentual'

/** "+4%"; sem percentual, o item não tem consumo ou foi consumido sem estar planejado. */
export function textoDoPercentual(l: LinhaDeConsumoDeOrdem): string {
  if (l.desvioPercentual != null) return formatarPercentual(l.desvioPercentual, true)
  return l.desvio ? 'Não planejado' : ''
}

/** Ordena pelo percentual, que se compara entre kg e peças; o não planejado é o maior desvio de todos. */
export const tamanhoDoDesvio = (l: LinhaDeConsumoDeOrdem) => l.desvioPercentual ?? (l.desvio ? Number.MAX_VALUE : null)

/** Gastou mais que o planejado = vermelho; menos = laranja; igual ou sem dado = cor padrão. */
export function corDoDesvio(desvio: number | null) {
  if (desvio == null || desvio === 0) return 'text.secondary'
  return desvio > 0 ? 'error.main' : 'warning.main'
}

/** Do maior desvio para o menor, tanto faz se para mais ou para menos. */
export const doMaiorDesvio = (linhas: LinhaDeConsumoDeOrdem[]) =>
  [...linhas].sort((a, b) => Math.abs(tamanhoDoDesvio(b) ?? 0) - Math.abs(tamanhoDoDesvio(a) ?? 0))
