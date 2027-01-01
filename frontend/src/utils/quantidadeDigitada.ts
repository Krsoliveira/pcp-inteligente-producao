import { formatarQuantidade } from './formatacao'

/** Mesmos limites do servidor: NUMERIC(12, 4). */
const MAIOR_PARTE_INTEIRA = 8
const MAXIMO_DE_DECIMAIS = 4

const SO_DECIMAL = /^\d+(,\d+)?$/
/** O ponto só pode ser de milhar quando há vírgula depois dele ou mais de um ponto. */
const COM_MILHAR = /^\d{1,3}(\.\d{3})+,\d+$|^\d{1,3}(\.\d{3}){2,}$/
const PONTO_DECIMAL = /^\d+\.\d+$/
/** "1.500" é mil e quinhentos para uns e um e meio para outros; "0.500" e "1500.250" só podem ser decimais. */
const PONTO_AMBIGUO = /^[1-9]\d{0,2}\.\d{3}$/

export type QuantidadeDigitada = { valor: number } | { erro: string }

/**
 * Quantidade digitada, maior que zero. O que pode ser lido de dois jeitos é recusado com a explicação: adivinhar
 * trocaria o valor sem aviso.
 */
export function lerQuantidadeDigitada(texto: string): QuantidadeDigitada {
  const digitado = texto.trim()
  if (digitado === '') return { erro: 'Informe a quantidade.' }

  if (PONTO_AMBIGUO.test(digitado)) {
    const inteiro = digitado.replace('.', '')
    const decimal = formatarQuantidade(Number(digitado))
    return { erro: `"${digitado}" pode ser lido de dois jeitos. Escreva ${inteiro} ou ${decimal}.` }
  }

  const normalizado = normalizar(digitado)
  if (normalizado === null) return { erro: 'Use só números, com vírgula para os decimais. Ex.: 1500,5.' }

  const [inteiros, decimais = ''] = normalizado.split('.')
  if (inteiros.replace(/^0+/, '').length > MAIOR_PARTE_INTEIRA)
    return { erro: `Use até ${MAIOR_PARTE_INTEIRA} dígitos antes da vírgula.` }
  if (decimais.length > MAXIMO_DE_DECIMAIS) return { erro: `Use até ${MAXIMO_DE_DECIMAIS} casas decimais.` }

  const valor = Number(normalizado)
  return valor > 0 ? { valor } : { erro: 'A quantidade precisa ser maior que zero.' }
}

function normalizar(digitado: string): string | null {
  if (SO_DECIMAL.test(digitado)) return digitado.replace(',', '.')
  if (COM_MILHAR.test(digitado)) return digitado.replace(/\./g, '').replace(',', '.')
  return PONTO_DECIMAL.test(digitado) ? digitado : null
}

/** O número como a pessoa digitaria, sem separador de milhar, para preencher o campo na edição. */
export const paraDigitar = (valor: number | null): string => (valor === null ? '' : String(valor).replace('.', ','))
