export type CelulaCsv = string | number | null

/** Marca de UTF-8: sem ela o Excel abre o arquivo com os acentos trocados. */
const BOM = '\uFEFF'
/** No Excel em português a vírgula é decimal, então o separador é ponto e vírgula. */
const SEPARADOR = ';'
const FIM_DE_LINHA = '\r\n'

/** O Excel executa como fórmula o texto que começa assim, e o texto vem de cadastros. O apóstrofo o mantém como texto. */
const COMECO_DE_FORMULA = /^[=+\-@\t\r]/
const PRECISA_DE_ASPAS = /[;"\r\n]/

function escrever(celula: CelulaCsv): string {
  if (celula === null) return ''
  // Número não passa pela proteção de fórmula: "-2" precisa continuar número.
  if (typeof celula === 'number') return String(celula).replace('.', ',')
  const seguro = COMECO_DE_FORMULA.test(celula) ? `'${celula}` : celula
  return PRECISA_DE_ASPAS.test(seguro) ? `"${seguro.replace(/"/g, '""')}"` : seguro
}

/** Texto do CSV no formato que o Excel em português abre direto. */
export const montarCsv = (cabecalho: string[], linhas: CelulaCsv[][]): string =>
  BOM + [cabecalho, ...linhas].map((linha) => linha.map(escrever).join(SEPARADOR) + FIM_DE_LINHA).join('')

/** Entrega o arquivo ao usuário como download, sem passar pelo servidor. */
export function baixarCsv(nomeDoArquivo: string, conteudo: string) {
  const url = URL.createObjectURL(new Blob([conteudo], { type: 'text/csv;charset=utf-8' }))
  const link = document.createElement('a')
  link.href = url
  link.download = nomeDoArquivo
  link.click()
  // No próximo ciclo: liberar na hora cancela o download em alguns navegadores.
  setTimeout(() => URL.revokeObjectURL(url))
}
