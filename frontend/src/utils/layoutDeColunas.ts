import type { LayoutDeRelatorio } from '../types'

/** Uma coluna na janela do PDF, na ordem em que aparece. */
export interface EscolhaDeColuna {
  chave: string
  rotulo: string
  marcada: boolean
}

type Coluna = Pick<EscolhaDeColuna, 'chave' | 'rotulo'>

export const todasAsColunas = (colunas: Coluna[]): EscolhaDeColuna[] =>
  colunas.map(({ chave, rotulo }) => ({ chave, rotulo, marcada: true }))

export const chavesMarcadas = (escolha: EscolhaDeColuna[]): string[] =>
  escolha.filter((c) => c.marcada).map((c) => c.chave)

/**
 * As colunas do layout, na ordem dele, seguidas das demais desmarcadas. Coluna que não existe mais é ignorada; se não
 * sobrar nenhuma, valem todas.
 */
export function aplicarLayout(colunas: Coluna[], layout: Pick<LayoutDeRelatorio, 'colunas'>): EscolhaDeColuna[] {
  const doLayout = layout.colunas.flatMap((chave) => colunas.filter((c) => c.chave === chave))
  if (doLayout.length === 0) return todasAsColunas(colunas)
  const demais = colunas.filter((c) => !doLayout.includes(c))
  return [...todasAsColunas(doLayout), ...todasAsColunas(demais).map((c) => ({ ...c, marcada: false }))]
}
