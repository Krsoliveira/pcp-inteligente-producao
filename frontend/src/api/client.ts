import axios, { type AxiosError } from 'axios'
import { tokenGuardadoNoNavegador, useAuthStore } from '../store/authStore'
import { LOGIN_COM_SESSAO_SUBSTITUIDA } from '../utils/motivoDoLogin'

/**
 * Instância Axios compartilhada.
 * - baseURL '/api' é redirecionada para o backend pelo proxy do Vite (dev)
 *   ou pelo reverse proxy em produção.
 * - Interceptor de request: injeta o token JWT em cada chamada autenticada.
 * - Interceptor de response: em caso de 401, desloga e redireciona para /login,
 *   a menos que já exista uma sessão mais nova neste navegador.
 *   Rotas de autenticação ficam de fora: um 401 no login significa credenciais
 *   inválidas e deve ser mostrado na própria tela, sem recarregar a página.
 */
export const apiClient = axios.create({
  baseURL: '/api',
  headers: { 'Content-Type': 'application/json' },
})

function cabecalhoDeAutorizacao(token: string): string {
  return `Bearer ${token}`
}

function codigoDoErro(error: AxiosError): string | undefined {
  return (error.response?.data as { codigo?: string } | undefined)?.codigo
}

function tratarSessaoRecusada(error: AxiosError) {
  const { token, logout } = useAuthStore.getState()
  const recusado = error.config?.headers.Authorization
  // A recusa é de um token anterior ao atual (ex.: requisição que terminou depois da troca de senha).
  if (token && recusado !== cabecalhoDeAutorizacao(token)) return

  // Outra aba entrou de novo. Recarregar usa a sessão dela e descarta os dados desta, que pode ser de outra conta.
  const guardado = tokenGuardadoNoNavegador()
  if (guardado && guardado !== token) {
    window.location.reload()
    return
  }

  logout()
  window.location.href = codigoDoErro(error) === 'SESSAO_SUBSTITUIDA' ? LOGIN_COM_SESSAO_SUBSTITUIDA : '/login'
}

apiClient.interceptors.request.use((config) => {
  const token = useAuthStore.getState().token
  if (token) {
    config.headers.Authorization = cabecalhoDeAutorizacao(token)
  }
  return config
})

apiClient.interceptors.response.use(
  (response) => response,
  (error: unknown) => {
    const rotaDeAutenticacao = axios.isAxiosError(error) && error.config?.url?.startsWith('/v1/auth/')
    if (axios.isAxiosError(error) && error.response?.status === 401 && !rotaDeAutenticacao) {
      tratarSessaoRecusada(error)
    }
    // Um gestor redefiniu a senha com a sessão aberta (ADR-0021): o servidor passa a recusar tudo com este código.
    const codigo = axios.isAxiosError(error) ? codigoDoErro(error) : undefined
    if (codigo === 'TROCAR_SENHA' && window.location.pathname !== '/minha-senha') {
      window.location.href = '/minha-senha'
    }
    return Promise.reject(error)
  },
)
