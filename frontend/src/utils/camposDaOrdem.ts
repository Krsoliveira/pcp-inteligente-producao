/** Mantém só os dígitos e tira os zeros à esquerda ("080" vira "80"). */
export function apenasDigitosSemZeroAEsquerda(texto: string): string {
  return texto.replace(/\D/g, '').replace(/^0+(?=\d)/, '')
}
