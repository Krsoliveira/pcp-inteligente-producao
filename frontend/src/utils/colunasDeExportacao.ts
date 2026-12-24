import { montarCsv, type CelulaCsv } from './csv'
import { formatarQuantidade } from './formatacao'

/** Uma coluna que pode sair em arquivo. O CSV leva todas; o PDF, as que a pessoa escolher. */
export interface ColunaDeExportacao<T> {
  /** Identifica a coluna em um layout salvo: não mude depois de publicada. */
  chave: string
  rotulo: string
  valor: (item: T) => CelulaCsv
  /** Alinha à direita no PDF. */
  numerica?: boolean
}

export const colunasEmCsv = <T>(colunas: ColunaDeExportacao<T>[], itens: T[]): string =>
  montarCsv(
    colunas.map((c) => c.rotulo),
    itens.map((item) => colunas.map((c) => c.valor(item))),
  )

/** Como o valor é lido por uma pessoa: "1.234,5" em vez do número cru do CSV, e um traço no lugar do vazio. */
export function textoParaLeitura(valor: CelulaCsv): string {
  if (valor === null || valor === '') return '—'
  return typeof valor === 'number' ? formatarQuantidade(valor) : valor
}
