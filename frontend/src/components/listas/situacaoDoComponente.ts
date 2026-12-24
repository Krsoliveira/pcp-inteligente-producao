import type { Palette } from '@mui/material/styles'
import type { ComparacaoDeVersoes, ItemComparado } from '../../types'

export type Situacao = 'alterado' | 'adicionado' | 'removido' | 'igual'

/** Tom escuro do tema em cada situação: o texto fica sobre fundo tingido da mesma cor (design-system.md). */
export const COR_DA_SITUACAO: Record<Situacao, (paleta: Palette) => string> = {
  alterado: (p) => p.warning.dark,
  adicionado: (p) => p.success.main,
  removido: (p) => p.error.dark,
  igual: (p) => p.grey[700],
}

export const contagem = (n: number, singular: string, plural: string) => `${n} ${n === 1 ? singular : plural}`

/** Linhas da comparação, das diferenças para o que não mudou. */
export function linhasDa(comparacao: ComparacaoDeVersoes): Array<{ situacao: Situacao; item: ItemComparado }> {
  return [
    ...comparacao.alterados.map((item) => ({ situacao: 'alterado' as const, item })),
    ...comparacao.adicionados.map((item) => ({ situacao: 'adicionado' as const, item })),
    ...comparacao.removidos.map((item) => ({ situacao: 'removido' as const, item })),
    ...comparacao.iguais.map((item) => ({ situacao: 'igual' as const, item })),
  ]
}
