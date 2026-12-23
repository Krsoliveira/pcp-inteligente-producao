import type { QueryClient } from '@tanstack/react-query'
import { apiClient } from './client'
import type { CadastrarCentroRequest, CentroDeTrabalho, EditarCentroRequest, FiltroCentros, PaginaDe } from '../types'

const ROTA = '/v1/centros-de-trabalho'

/** Uma página de centros em ordem alfabética, já filtrada pelo servidor. */
export const pesquisarCentros = async (filtro: FiltroCentros): Promise<PaginaDe<CentroDeTrabalho>> => {
  const { data } = await apiClient.get<PaginaDe<CentroDeTrabalho>>(ROTA, { params: filtro })
  return data
}

export const buscarCentro = async (id: string): Promise<CentroDeTrabalho> => {
  const { data } = await apiClient.get<CentroDeTrabalho>(`${ROTA}/${id}`)
  return data
}

export const cadastrarCentro = async (payload: CadastrarCentroRequest): Promise<CentroDeTrabalho> => {
  const { data } = await apiClient.post<CentroDeTrabalho>(ROTA, payload)
  return data
}

export const editarCentro = async (id: string, payload: EditarCentroRequest): Promise<CentroDeTrabalho> => {
  const { data } = await apiClient.put<CentroDeTrabalho>(`${ROTA}/${id}`, payload)
  return data
}

export const desativarCentro = async (id: string): Promise<CentroDeTrabalho> => {
  const { data } = await apiClient.post<CentroDeTrabalho>(`${ROTA}/${id}/desativar`)
  return data
}

export const reativarCentro = async (id: string): Promise<CentroDeTrabalho> => {
  const { data } = await apiClient.post<CentroDeTrabalho>(`${ROTA}/${id}/reativar`)
  return data
}

/** As ordens entram porque mostram o nome do centro, e renomear vale para todas elas (ADR-0043). */
export function invalidarCentros(queryClient: QueryClient) {
  for (const chave of ['centros-de-trabalho', 'ordens', 'ordem', 'auditoria']) {
    queryClient.invalidateQueries({ queryKey: [chave] })
  }
}
