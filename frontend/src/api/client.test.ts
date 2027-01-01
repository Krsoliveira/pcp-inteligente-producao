import { AxiosError, type AxiosAdapter, type InternalAxiosRequestConfig } from 'axios'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { useAuthStore } from '../store/authStore'
import { apiClient } from './client'

const adaptadorOriginal = apiClient.defaults.adapter
const localizacaoOriginal = window.location

function responder(status: number, data: unknown): AxiosAdapter {
  return (config: InternalAxiosRequestConfig) =>
    Promise.reject(
      new AxiosError('falha', 'ERR_BAD_RESPONSE', config, null, { status, statusText: '', data, headers: {}, config }),
    )
}

function simularLocalizacao(pathname: string) {
  const local = { pathname, href: pathname, reload: vi.fn() }
  Object.defineProperty(window, 'location', { configurable: true, value: local })
  return local
}

describe('apiClient: resposta do servidor', () => {
  beforeEach(() => simularLocalizacao('/ordens'))
  afterEach(() => {
    apiClient.defaults.adapter = adaptadorOriginal
    Object.defineProperty(window, 'location', { configurable: true, value: localizacaoOriginal })
    vi.restoreAllMocks()
  })

  it('403 com codigo TROCAR_SENHA leva à tela de troca de senha e repassa o erro', async () => {
    const local = simularLocalizacao('/ordens')
    apiClient.defaults.adapter = responder(403, {
      codigo: 'TROCAR_SENHA',
      detail: 'Defina uma nova senha para continuar.',
    })

    await expect(apiClient.get('/v1/ordens')).rejects.toBeInstanceOf(AxiosError)

    expect(local.href).toBe('/minha-senha')
  })

  it('já na tela de troca de senha não redireciona de novo (evita laço)', async () => {
    const local = simularLocalizacao('/minha-senha')
    apiClient.defaults.adapter = responder(403, { codigo: 'TROCAR_SENHA' })

    await expect(apiClient.get('/v1/acessos/eu')).rejects.toBeInstanceOf(AxiosError)

    expect(local.href).toBe('/minha-senha')
    expect(local.pathname).toBe('/minha-senha')
  })

  it('um 403 comum (sem permissão) não redireciona', async () => {
    const local = simularLocalizacao('/ordens')
    apiClient.defaults.adapter = responder(403, { detail: 'Sem permissão.' })

    await expect(apiClient.get('/v1/materiais')).rejects.toBeInstanceOf(AxiosError)

    expect(local.href).toBe('/ordens')
  })

  it('422 de senha atual errada não desloga nem redireciona (só o 401 desloga)', async () => {
    const local = simularLocalizacao('/minha-senha')
    apiClient.defaults.adapter = responder(422, { detail: 'A senha atual não confere.' })

    await expect(apiClient.put('/v1/acessos/minha-senha', {})).rejects.toBeInstanceOf(AxiosError)

    expect(local.href).toBe('/minha-senha')
  })
})

/** Outra aba do mesmo navegador grava a sessão dela sem mudar o que esta aba tem na memória. */
function outraAbaGuarda(token: string | null) {
  localStorage.setItem('pcp-auth', JSON.stringify({ state: { token }, version: 0 }))
}

function sessaoGuardada(): string | null {
  return JSON.parse(localStorage.getItem('pcp-auth') ?? 'null')?.state.token ?? null
}

describe('apiClient: sessão recusada (401)', () => {
  let local: ReturnType<typeof simularLocalizacao>

  beforeEach(() => {
    local = simularLocalizacao('/ordens')
    useAuthStore.getState().login('token-antigo')
  })
  afterEach(() => {
    apiClient.defaults.adapter = adaptadorOriginal
    Object.defineProperty(window, 'location', { configurable: true, value: localizacaoOriginal })
    useAuthStore.getState().logout()
  })

  it('CA-09: sessão aberta em outro lugar leva ao login com o motivo', async () => {
    apiClient.defaults.adapter = responder(401, { codigo: 'SESSAO_SUBSTITUIDA' })

    await expect(apiClient.get('/v1/ordens')).rejects.toBeInstanceOf(AxiosError)

    expect(local.href).toBe('/login?motivo=sessao-substituida')
    expect(sessaoGuardada()).toBeNull()
  })

  it.each([
    ['sem corpo', ''],
    ['com outro código', { codigo: 'OUTRO' }],
  ])('CA-09: 401 comum (%s) leva ao login sem motivo', async (_caso, corpo) => {
    apiClient.defaults.adapter = responder(401, corpo)

    await expect(apiClient.get('/v1/ordens')).rejects.toBeInstanceOf(AxiosError)

    expect(local.href).toBe('/login')
    expect(sessaoGuardada()).toBeNull()
  })

  it('CA-10: com sessão nova aberta em outra aba, recarrega para usá-la e não a apaga', async () => {
    outraAbaGuarda('token-novo')
    apiClient.defaults.adapter = responder(401, { codigo: 'SESSAO_SUBSTITUIDA' })

    await expect(apiClient.get('/v1/ordens')).rejects.toBeInstanceOf(AxiosError)

    expect(local.reload).toHaveBeenCalledOnce()
    expect(local.href).toBe('/ordens')
    expect(sessaoGuardada()).toBe('token-novo')
  })

  it.each([
    ['a outra aba saiu', () => outraAbaGuarda(null)],
    ['o valor guardado está corrompido', () => localStorage.setItem('pcp-auth', '{')],
  ])('sem sessão nova para usar (%s), vai ao login em vez de recarregar', async (_caso, preparar) => {
    preparar()
    apiClient.defaults.adapter = responder(401, '')

    await expect(apiClient.get('/v1/ordens')).rejects.toBeInstanceOf(AxiosError)

    expect(local.reload).not.toHaveBeenCalled()
    expect(local.href).toBe('/login')
  })

  it('CA-11: 401 de uma requisição anterior ao login novo não desloga', async () => {
    const recusar = responder(401, { codigo: 'SESSAO_SUBSTITUIDA' })
    apiClient.defaults.adapter = (config) => {
      useAuthStore.getState().login('token-novo')
      return recusar(config)
    }

    await expect(apiClient.get('/v1/ordens')).rejects.toBeInstanceOf(AxiosError)

    expect(useAuthStore.getState().token).toBe('token-novo')
    expect(sessaoGuardada()).toBe('token-novo')
    expect(local.href).toBe('/ordens')
    expect(local.reload).not.toHaveBeenCalled()
  })
})
