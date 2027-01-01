import { useState } from 'react'
import { useSincronizarAoMudar } from './useSincronizarAoMudar'

export interface SelecaoDeLinhas {
  marcada: (id: string) => boolean
  alternar: (id: string) => void
  /** Marca todas as linhas visíveis ou, se já estiverem todas marcadas, desmarca. */
  alternarTodas: () => void
  quantidade: number
  total: number
}

/**
 * Linhas marcadas de uma tabela. Vale só para o que está na tela: quando as linhas visíveis mudam (página, pesquisa ou
 * filtro de coluna), a seleção recomeça, para ninguém agir sobre uma linha que não está vendo. Reordenar não muda nada.
 */
export function useSelecaoDeLinhas(idsVisiveis: string[]): SelecaoDeLinhas {
  const [marcadas, setMarcadas] = useState<ReadonlySet<string>>(new Set())
  useSincronizarAoMudar([[...idsVisiveis].sort().join()], () => setMarcadas(new Set()))

  const alternar = (id: string) =>
    setMarcadas((atuais) => {
      const novas = new Set(atuais)
      if (!novas.delete(id)) novas.add(id)
      return novas
    })
  const alternarTodas = () => setMarcadas(marcadas.size === idsVisiveis.length ? new Set() : new Set(idsVisiveis))

  return {
    marcada: (id) => marcadas.has(id),
    alternar,
    alternarTodas,
    quantidade: marcadas.size,
    total: idsVisiveis.length,
  }
}
