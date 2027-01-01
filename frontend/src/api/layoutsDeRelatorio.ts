import { apiClient } from './client'
import type { ConteudoDoLayout, LayoutDeRelatorio, RelatorioComLayout } from '../types'

const ROTA = '/v1/layouts-de-relatorio'

/** Os layouts de quem está logado, em ordem alfabética. */
export const listarLayouts = async (relatorio: RelatorioComLayout): Promise<LayoutDeRelatorio[]> => {
  const { data } = await apiClient.get<LayoutDeRelatorio[]>(ROTA, { params: { relatorio } })
  return data
}

export const criarLayout = async (
  relatorio: RelatorioComLayout,
  conteudo: ConteudoDoLayout,
): Promise<LayoutDeRelatorio> => {
  const { data } = await apiClient.post<LayoutDeRelatorio>(ROTA, { relatorio, ...conteudo })
  return data
}

export const alterarLayout = async (
  id: string,
  payload: ConteudoDoLayout & { versao: number },
): Promise<LayoutDeRelatorio> => {
  const { data } = await apiClient.put<LayoutDeRelatorio>(`${ROTA}/${id}`, payload)
  return data
}

export const excluirLayout = async (id: string): Promise<void> => {
  await apiClient.delete(`${ROTA}/${id}`)
}
