import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { consultarEstoque } from '../api/estoque'
import { listarLotesPorMaterial } from '../api/lotes'
import { definirEstoqueMinimo } from '../api/materiais'
import { erroHttp } from '../test/erros'
import { TODAS_AS_PERMISSOES, lote, material, posicaoEstoque } from '../test/fabricas'
import { renderizarTela } from '../test/renderizar'
import type { Permissao, PosicaoEstoque } from '../types'
import { EstoqueMaterialPage } from './EstoqueMaterialPage'

vi.mock('../api/estoque', async (original) => ({ ...await original<typeof import('../api/estoque')>(), consultarEstoque: vi.fn() }))
vi.mock('../api/lotes', () => ({ listarLotesPorMaterial: vi.fn() }))
vi.mock('../api/materiais', () => ({ definirEstoqueMinimo: vi.fn() }))

const definir = vi.mocked(definirEstoqueMinimo)
const semDefinirMinimo = TODAS_AS_PERMISSOES.filter((p) => p !== 'MATERIAL_DEFINIR_ESTOQUE_MINIMO')
const conflito = () => erroHttp(409, { codigo: 'EDICAO_CONCORRENTE', detail: 'O material foi alterado por outra pessoa.' })

function montar(posicao: Partial<PosicaoEstoque> = {}, permissoes?: Permissao[]) {
  vi.mocked(consultarEstoque).mockResolvedValue([posicaoEstoque(posicao)])
  return renderizarTela(<EstoqueMaterialPage />, { rotas: ['/estoque/m-2'], padrao: '/estoque/:materialId', permissoes })
}

const abrir = async (botao: string) => {
  await userEvent.click(await screen.findByRole('button', { name: botao }))
  return screen.findByRole('dialog')
}
const campo = () => screen.getByRole('textbox', { name: /Estoque mínimo/ })
const digitar = async (texto: string) => {
  await userEvent.clear(campo())
  await userEvent.type(campo(), `${texto}{Enter}`)
}

beforeEach(() => {
  definir.mockReset().mockResolvedValue(material())
  vi.mocked(consultarEstoque).mockReset()
  vi.mocked(listarLotesPorMaterial).mockReset().mockResolvedValue([lote()])
})

describe('EstoqueMaterialPage: estoque mínimo', () => {
  it('CA-01, CA-11: define o mínimo digitado com milhar e decimal, com a versão lida, e a tela mostra o valor novo', async () => {
    montar({ versaoDoMaterial: 3 })
    expect(await screen.findByText('Não definido')).toBeInTheDocument()
    await abrir('Definir mínimo')
    vi.mocked(consultarEstoque).mockResolvedValue([posicaoEstoque({ estoqueMinimo: 1500.5, abaixoDoMinimo: true, versaoDoMaterial: 4 })])

    await digitar('1.500,5')

    expect(definir).toHaveBeenCalledWith('m-2', { quantidade: 1500.5, versao: 3 })
    expect(await screen.findByText('1.500,5 kg')).toBeInTheDocument()
    expect(screen.getByText('Abaixo do mínimo')).toBeInTheDocument()
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
  })

  it('CA-11: valor ambíguo é recusado com a explicação, sem enviar', async () => {
    montar()
    await abrir('Definir mínimo')

    await digitar('1.500')

    expect(campo()).toHaveAccessibleDescription('"1.500" pode ser lido de dois jeitos. Escreva 1500 ou 1,5.')
    expect(campo()).toBeInvalid()
    expect(definir).not.toHaveBeenCalled()
  })

  it('CA-01: remove o mínimo', async () => {
    montar({ estoqueMinimo: 500, versaoDoMaterial: 1 })
    await abrir('Alterar mínimo')
    expect(campo()).toHaveValue('500')

    await userEvent.click(screen.getByRole('button', { name: 'Remover mínimo' }))

    expect(definir).toHaveBeenCalledWith('m-2', { quantidade: null, versao: 1 })
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
  })

  it('salvar sem mudar o valor fecha sem enviar; sem mínimo não há o que remover', async () => {
    const { unmount } = montar({ estoqueMinimo: 500 })
    await abrir('Alterar mínimo')
    await digitar('500,0')
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
    expect(definir).not.toHaveBeenCalled()
    unmount()

    montar()
    await abrir('Definir mínimo')
    expect(screen.queryByRole('button', { name: 'Remover mínimo' })).not.toBeInTheDocument()
  })

  it('CA-07: no conflito, avisa, bloqueia o salvar e recomeça do valor atual', async () => {
    definir.mockRejectedValueOnce(conflito())
    montar({ estoqueMinimo: 500, versaoDoMaterial: 1 })
    const janela = await abrir('Alterar mínimo')
    vi.mocked(consultarEstoque).mockResolvedValue([posicaoEstoque({ estoqueMinimo: 700, versaoDoMaterial: 2 })])
    await digitar('600')

    expect(await within(janela).findByText('O material foi alterado por outra pessoa.')).toBeInTheDocument()
    expect(within(janela).getByRole('button', { name: 'Salvar' })).toBeDisabled()
    await userEvent.click(within(janela).getByRole('button', { name: 'Carregar valor atual' }))
    await waitFor(() => expect(campo()).toHaveValue('700'))

    await digitar('600')
    expect(definir).toHaveBeenLastCalledWith('m-2', { quantidade: 600, versao: 2 })
  })

  it('outra falha mantém o que foi digitado e deixa tentar de novo', async () => {
    definir.mockRejectedValueOnce(erroHttp(503))
    montar()
    const janela = await abrir('Definir mínimo')
    await digitar('600')

    expect(await within(janela).findByText(/temporariamente indisponível/)).toBeInTheDocument()
    expect(campo()).toHaveValue('600')
    expect(within(janela).getByRole('button', { name: 'Salvar' })).toBeEnabled()
  })

  it('CA-09: sem a permissão, vê o mínimo mas não a ação', async () => {
    montar({ estoqueMinimo: 500 }, semDefinirMinimo)

    expect(await screen.findByText('500 kg')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /mínimo/ })).not.toBeInTheDocument()
  })
})

describe('EstoqueMaterialPage: saldo indisponível', () => {
  it('CA-15: avisa que não conta como saldo e mostra só os lotes bloqueados ou vencidos que têm saldo', async () => {
    vi.mocked(listarLotesPorMaterial).mockResolvedValue([
      lote({ id: '1', numeroLote: 'LIVRE' }),
      lote({ id: '2', numeroLote: 'BLOQUEADO-1', status: 'BLOQUEADO', saldo: 30 }),
      lote({ id: '3', numeroLote: 'VENCIDO-1', validadeExpirada: true, dataValidade: '2026-01-01', saldo: 20 }),
      lote({ id: '4', numeroLote: 'VAZIO', status: 'BLOQUEADO', saldo: 0 }),
    ])
    montar({ saldoIndisponivel: 50, estoqueMinimo: 100 })

    expect(await screen.findByRole('alert')).toHaveTextContent(
      '50 kg em lotes bloqueados ou vencidos. Essa quantidade não conta como saldo nem entra na comparação com o mínimo.')
    await screen.findByText('LIVRE')
    await userEvent.click(screen.getByRole('button', { name: 'Ver esses lotes' }))

    expect(screen.getByRole('region', { name: 'Lotes do material' })).toHaveFocus()
    expect(screen.getByText('BLOQUEADO-1')).toBeInTheDocument()
    expect(screen.getByText('VENCIDO-1')).toBeInTheDocument()
    expect(screen.queryByText('LIVRE')).not.toBeInTheDocument()
    expect(screen.queryByText('VAZIO')).not.toBeInTheDocument()
  })

  it('CA-15: sem saldo indisponível, o aviso não aparece', async () => {
    montar({ estoqueMinimo: 100 })

    await screen.findByText('LOTE-A1')
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
  })
})
