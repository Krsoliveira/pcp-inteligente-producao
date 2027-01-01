import { create } from 'zustand'
import { persist } from 'zustand/middleware'

const CHAVE_DA_SESSAO = 'pcp-auth'

interface AuthState {
  token: string | null
  login: (token: string) => void
  logout: () => void
  isAuthenticated: () => boolean
}

/**
 * Estado global de autenticação.
 * O token JWT é persistido no localStorage ('pcp-auth') para sobreviver
 * a recarregamentos de página.
 */
export const useAuthStore = create<AuthState>()(
  persist(
    (set, get) => ({
      token: null,
      login: (token) => set({ token }),
      logout: () => set({ token: null }),
      isAuthenticated: () => !!get().token,
    }),
    { name: CHAVE_DA_SESSAO },
  ),
)

/** Token gravado no navegador. Difere do que está na memória quando outra aba entrou ou saiu depois desta. */
export function tokenGuardadoNoNavegador(): string | null {
  try {
    const guardado = JSON.parse(localStorage.getItem(CHAVE_DA_SESSAO) ?? 'null') as {
      state?: { token?: string | null }
    } | null
    return guardado?.state?.token ?? null
  } catch {
    // Valor corrompido equivale a não haver sessão guardada: a pessoa entra de novo.
    return null
  }
}
