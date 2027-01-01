import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { renderizarTela } from '../../test/renderizar'
import { enderecoDoLote } from '../../utils/enderecoDoLote'
import { criarLeitorDeVideo } from '../../utils/leitorDeQr'
import { LerQr } from './LerQr'

vi.mock('../../utils/leitorDeQr', () => ({ criarLeitorDeVideo: vi.fn() }))

const ID = 'd027ea11-ef44-4c8a-a91b-ca0fd0f1f951'
const abrirCamera = vi.fn()
const desligarFaixa = vi.fn()
const lerQuadro = vi.fn<() => string | null>()

const falhaDaCamera = (nome: string) => Object.assign(new Error(nome), { name: nome })
const simularCamera = (dispositivos: unknown) =>
  Object.defineProperty(navigator, 'mediaDevices', { configurable: true, value: dispositivos })

describe('LerQr', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    abrirCamera.mockReset().mockResolvedValue({ getTracks: () => [{ stop: desligarFaixa }] })
    lerQuadro.mockReset().mockReturnValue(null)
    vi.mocked(criarLeitorDeVideo).mockReturnValue(lerQuadro)
    vi.spyOn(HTMLMediaElement.prototype, 'play').mockResolvedValue()
    simularCamera({ getUserMedia: abrirCamera })
  })

  afterEach(() => {
    vi.restoreAllMocks()
    Reflect.deleteProperty(navigator, 'mediaDevices')
  })

  const abrir = async () => {
    renderizarTela(<LerQr />, { rotas: ['/estoque'], padrao: '/estoque' })
    await userEvent.click(screen.getByRole('button', { name: 'Ler QR' }))
  }

  it('só pede a câmera depois do clique, sem microfone e preferindo a traseira', async () => {
    await abrir()

    expect(await screen.findByText(/Aponte para o QR code/)).toBeInTheDocument()
    expect(abrirCamera).toHaveBeenCalledExactlyOnceWith(
      expect.objectContaining({
        audio: false,
        video: expect.objectContaining({ facingMode: { ideal: 'environment' } }),
      }),
    )
  })

  it('abre o lote da etiqueta e desliga a câmera', async () => {
    lerQuadro.mockReturnValue(enderecoDoLote(ID))
    await abrir()

    await waitFor(() => expect(screen.getByTestId('rota')).toHaveTextContent(`/lotes/${ID}`))
    expect(desligarFaixa).toHaveBeenCalled()
  })

  it('avisa e não sai da tela com um QR de fora do sistema', async () => {
    lerQuadro.mockReturnValue(`https://exemplo.test/lotes/${ID}`)
    await abrir()

    expect(await screen.findByText('Este QR code não é de uma etiqueta deste sistema.')).toBeInTheDocument()
    expect(screen.getByTestId('rota')).toHaveTextContent('/estoque')
    expect(desligarFaixa).not.toHaveBeenCalled()
  })

  it('desliga a câmera ao fechar a janela', async () => {
    await abrir()
    await screen.findByText(/Aponte para o QR code/)

    await userEvent.click(screen.getByRole('button', { name: 'Fechar' }))

    await waitFor(() => expect(desligarFaixa).toHaveBeenCalled())
  })

  it('desliga a câmera liberada depois que a janela já fechou', async () => {
    let liberar = (_fluxo: unknown) => {}
    abrirCamera.mockReturnValue(
      new Promise((resolve) => {
        liberar = resolve
      }),
    )
    await abrir()
    await userEvent.click(screen.getByRole('button', { name: 'Fechar' }))
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())

    liberar({ getTracks: () => [{ stop: desligarFaixa }] })

    await waitFor(() => expect(desligarFaixa).toHaveBeenCalled())
    expect(criarLeitorDeVideo).not.toHaveBeenCalled()
  })

  it.each([
    ['NotAllowedError', /não liberou a câmera/],
    ['NotFoundError', /Nenhuma câmera/],
    ['NotReadableError', /Não foi possível usar a câmera/],
  ])('explica a falha %s e deixa digitar o número', async (nome, mensagem) => {
    abrirCamera.mockRejectedValue(falhaDaCamera(nome))
    await abrir()
    expect(await screen.findByText(mensagem)).toBeInTheDocument()

    await userEvent.type(screen.getByLabelText('Número do lote'), ' LT-0001 {Enter}')

    await waitFor(() => expect(screen.getByTestId('rota')).toHaveTextContent('/lotes/resultados?busca=LT-0001'))
  })

  it('avisa quando o navegador não oferece câmera', async () => {
    simularCamera(undefined)
    await abrir()

    expect(await screen.findByText(/Nenhuma câmera/)).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Procurar' })).toBeDisabled()
  })
})
