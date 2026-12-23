export const CENTROS_DE_TRABALHO = [
  'Usinagem CNC',
  'Montagem',
  'Soldagem MIG/TIG',
  'Pintura Industrial',
  'Inspeção de Qualidade',
  'Fundição Sob Pressão',
  'Estamparia',
  'Tratamento Térmico',
]

/** Mantém só os dígitos e tira os zeros à esquerda ("080" vira "80"). */
export function apenasDigitosSemZeroAEsquerda(texto: string): string {
  return texto.replace(/\D/g, '').replace(/^0+(?=\d)/, '')
}
