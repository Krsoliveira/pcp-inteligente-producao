import type { QueryClient } from '@tanstack/react-query'
import { apiClient } from './client'
import type { FiltroEstoque, PaginaDe, PosicaoEstoque, ResumoEstoque } from '../types'

/** A posição de um material, sem baixar a dos outros. */
export const consultarEstoqueDoMaterial = async (materialId: string): Promise<PosicaoEstoque> => {
  const { data } = await apiClient.get<PosicaoEstoque>(`/v1/estoque/${materialId}`)
  return data
}

/** Uma página do estoque, já filtrada pelo servidor (entrada mais recente primeiro). */
export const pesquisarEstoque = async (filtro: FiltroEstoque): Promise<PaginaDe<PosicaoEstoque>> => {
  const { data } = await apiClient.get<PaginaDe<PosicaoEstoque>>('/v1/estoque/pesquisa', { params: filtro })
  return data
}

export const consultarResumoEstoque = async (): Promise<ResumoEstoque> => {
  const { data } = await apiClient.get<ResumoEstoque>('/v1/estoque/resumo')
  return data
}

/** O mínimo aparece na lista, no aviso e no cadastro do material, e a mudança vai para a trilha. */
export function invalidarEstoqueMinimo(queryClient: QueryClient) {
  for (const chave of ['estoque', 'materiais', 'auditoria']) {
    queryClient.invalidateQueries({ queryKey: [chave] })
  }
}
