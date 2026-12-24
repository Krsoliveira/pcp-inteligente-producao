import { apiClient } from './client'
import type { ConsumoMaterial, LancarConsumoRequest, LoteDoConsumo, RegistrarConsumoRequest } from '../types'

export const listarConsumosPorOrdem = async (ordemId: string): Promise<ConsumoMaterial[]> => {
  const { data } = await apiClient.get<ConsumoMaterial[]>(`/v1/ordens-producao/${ordemId}/consumos`)
  return data
}

export const registrarConsumo = async (
  ordemId: string,
  consumoId: string,
  payload: RegistrarConsumoRequest,
): Promise<ConsumoMaterial> => {
  const { data } = await apiClient.patch<ConsumoMaterial>(
    `/v1/ordens-producao/${ordemId}/consumos/${consumoId}`,
    payload,
  )
  return data
}

/** Lança de uma vez o consumo de linhas da lista e de itens fora dela; se qualquer linha for recusada, nada é lançado. */
export const lancarConsumo = async (ordemId: string, payload: LancarConsumoRequest): Promise<ConsumoMaterial[]> => {
  const { data } = await apiClient.post<ConsumoMaterial[]>(
    `/v1/ordens-producao/${ordemId}/consumos/lancamento`,
    payload,
  )
  return data
}

/** De quais lotes saiu o consumo e quanto volta a cada um no estorno. */
export const listarLotesDoConsumo = async (ordemId: string, consumoId: string): Promise<LoteDoConsumo[]> => {
  const { data } = await apiClient.get<LoteDoConsumo[]>(`/v1/ordens-producao/${ordemId}/consumos/${consumoId}/lotes`)
  return data
}

/** Desfaz um consumo registrado: devolve o saldo aos lotes e deixa a linha pendente (ADR-0041). */
export const estornarConsumo = async (ordemId: string, consumoId: string, motivo: string): Promise<void> => {
  await apiClient.post(`/v1/ordens-producao/${ordemId}/consumos/${consumoId}/estorno`, { motivo })
}
