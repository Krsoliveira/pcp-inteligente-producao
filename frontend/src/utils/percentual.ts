const PERCENTUAL_DIGITADO = /^\d{1,4}([.,]\d{1,2})?$/

/** Mesmo limite do servidor para o desvio mínimo. */
const MAIOR_PERCENTUAL = 1000

/**
 * Percentual digitado ("5" ou "7,5"): `null` se vazio, `NaN` se não for um número de 0 a 1000 com até duas casas.
 * "1.000" é recusado: o ponto poderia ser de milhar ou de decimal, e adivinhar mudaria o valor sem aviso.
 */
export function lerPercentual(texto: string): number | null {
  const digitado = texto.trim()
  if (digitado === '') return null
  const numero = PERCENTUAL_DIGITADO.test(digitado) ? Number(digitado.replace(',', '.')) : Number.NaN
  return numero <= MAIOR_PERCENTUAL ? numero : Number.NaN
}

/** "12,5%", com sinal de mais quando `comSinal`. */
export const formatarPercentual = (valor: number, comSinal = false) =>
  `${valor.toLocaleString('pt-BR', { maximumFractionDigits: 2, signDisplay: comSinal ? 'exceptZero' : 'auto' })}%`
