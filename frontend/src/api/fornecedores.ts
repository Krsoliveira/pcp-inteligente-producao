import type { QueryClient } from '@tanstack/react-query'
import { apiClient } from './client'
import type {
  CadastrarFornecedorRequest,
  EditarFornecedorRequest,
  FiltroFornecedores,
  Fornecedor,
  PaginaDe,
} from '../types'

const ROTA = '/v1/fornecedores'

/** Uma página de fornecedores em ordem alfabética, já filtrada pelo servidor. */
export const pesquisarFornecedores = async (filtro: FiltroFornecedores): Promise<PaginaDe<Fornecedor>> => {
  const { data } = await apiClient.get<PaginaDe<Fornecedor>>(ROTA, { params: filtro })
  return data
}

export const buscarFornecedor = async (id: string): Promise<Fornecedor> => {
  const { data } = await apiClient.get<Fornecedor>(`${ROTA}/${id}`)
  return data
}

export const cadastrarFornecedor = async (payload: CadastrarFornecedorRequest): Promise<Fornecedor> => {
  const { data } = await apiClient.post<Fornecedor>(ROTA, payload)
  return data
}

export const editarFornecedor = async (id: string, payload: EditarFornecedorRequest): Promise<Fornecedor> => {
  const { data } = await apiClient.put<Fornecedor>(`${ROTA}/${id}`, payload)
  return data
}

export const desativarFornecedor = async (id: string): Promise<Fornecedor> => {
  const { data } = await apiClient.post<Fornecedor>(`${ROTA}/${id}/desativar`)
  return data
}

export const reativarFornecedor = async (id: string): Promise<Fornecedor> => {
  const { data } = await apiClient.post<Fornecedor>(`${ROTA}/${id}/reativar`)
  return data
}

const CHAVES_QUE_MOSTRAM_O_FORNECEDOR = [
  'fornecedores',
  'notas-fiscais',
  'nota-fiscal',
  'lotes',
  'lote',
  'lote-rastreabilidade',
  'lotes-disponiveis',
  'lotes-do-consumo',
  'estoque',
  'auditoria',
]

/** Notas e lotes entram porque mostram o nome do fornecedor, e renomear vale para todos eles (ADR-0050). */
export function invalidarFornecedores(queryClient: QueryClient) {
  for (const chave of CHAVES_QUE_MOSTRAM_O_FORNECEDOR) {
    queryClient.invalidateQueries({ queryKey: [chave] })
  }
}
