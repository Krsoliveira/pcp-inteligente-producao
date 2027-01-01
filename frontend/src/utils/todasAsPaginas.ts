import type { PaginaDe } from '../types'

/** Máximo que o servidor devolve por página. */
export const TAMANHO_DA_PAGINA = 100
/** Mesmo limite do relatório de consumo de ordens. */
export const MAXIMO_DE_ITENS = 5000

/** A lista não pôde ser reunida por um motivo que a pessoa consegue resolver; a mensagem já é para ela. */
export class ListaIncompletaError extends Error {}

interface OpcoesDaBusca<T> {
  consultar: (pagina: { pagina: number; tamanho: number }) => Promise<PaginaDe<T>>
  identificar: (item: T) => string
  aoAvancar?: (recebidos: number, total: number) => void
}

/**
 * Reúne todas as páginas de uma pesquisa, uma por vez, para não sobrecarregar o servidor. Se os dados mudarem no meio, um
 * item pode trocar de página e sair repetido ou faltar: nesse caso falha, em vez de devolver uma lista errada.
 */
export async function buscarTodasAsPaginas<T>({ consultar, identificar, aoAvancar }: OpcoesDaBusca<T>): Promise<T[]> {
  const itens = new Map<string, T>()
  let total: number | null = null
  let recebidos = 0

  for (let pagina = 0; total === null || recebidos < total; pagina++) {
    const resposta = await consultar({ pagina, tamanho: TAMANHO_DA_PAGINA })
    if (resposta.total > MAXIMO_DE_ITENS) {
      throw new ListaIncompletaError(
        `A pesquisa passa de ${MAXIMO_DE_ITENS.toLocaleString('pt-BR')} linhas. Use os filtros para reduzir o resultado.`,
      )
    }
    total ??= resposta.total
    recebidos += resposta.itens.length
    resposta.itens.forEach((item) => itens.set(identificar(item), item))
    const terminouAntes = resposta.itens.length === 0 && recebidos < total
    if (resposta.total !== total || itens.size !== recebidos || terminouAntes) {
      throw new ListaIncompletaError('Os dados mudaram durante a exportação. Tente de novo.')
    }
    aoAvancar?.(recebidos, total)
  }
  return [...itens.values()]
}
