/** Sigla do tipo de ordem (ADR-0042). O servidor confere as mesmas regras. */

/** Usada nas ordens sem tipo, ou de tipo ainda sem sigla. */
export const SIGLA_RESERVADA = 'OP'
export const TAMANHO_MAXIMO_DA_SIGLA = 4

/** Só letras de A a Z, em maiúsculas. */
export function limparSigla(texto: string): string {
  return texto
    .toUpperCase()
    .replace(/[^A-Z]/g, '')
    .slice(0, TAMANHO_MAXIMO_DA_SIGLA)
}

/** O motivo da recusa, ou `null` se a sigla serve. */
export function erroDaSigla(sigla: string): string | null {
  if (sigla.length < 2) return 'A sigla deve ter de 2 a 4 letras.'
  if (sigla === SIGLA_RESERVADA) return `A sigla ${SIGLA_RESERVADA} é reservada às ordens sem tipo. Escolha outra.`
  return null
}
