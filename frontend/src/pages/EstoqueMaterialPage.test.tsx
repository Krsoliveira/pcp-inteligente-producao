import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { consultarEstoqueDoMaterial } from '../api/estoque'
import { pesquisarLotes } from '../api/lotes'
import { definirEstoqueMinimo } from '../api/materiais'
import { erroHttp } from '../test/erros'
import { TODAS_AS_PERMISSOES, lote, material, pagina, posicaoEstoque } from '../test/fabricas'
import { renderizarTela } from '../test/renderizar'
import type { Permissao, PosicaoEstoque } from '../types'
import { EstoqueMaterialPage } from './EstoqueMaterialPage'

vi.mock('../api/estoque', async (original) => ({
  ...(await original<typeof import('../api/estoque')>()),
  consultarEstoqueDoMaterial: vi.fn(),
}))
vi.mock('../api/lotes', () => ({ pesquisarLotes: vi.fn() }))
vi.mock('../api/materiais', () => ({ definirEstoqueMinimo: vi.fn() }))

const definir = vi.mocked(definirEstoqueMinimo)
const semDefinirMinimo = TODAS_AS_PERMISSOES.filter((p) => p !== 'MATERIAL_DEFINIR_ESTOQUE_MINIMO')
const conflito = () =>
  erroHttp(409, { codigo: 'EDICAO_CONCORRENTE', detail: 'O material foi alterado por outra pessoa.' })

function montar(posicao: Partial<PosicaoEstoque> = {}, permissoes?: Permissao[]) {
  vi.mocked(consultarEstoqueDoMaterial).mockResolvedValue(posicaoEstoque(posicao))
  return renderizarTela(<EstoqueMaterialPage />, {
    rotas: ['/estoque/m-2'],
    padrao: '/estoque/:materialId',
    permissoes,
  })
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
  vi.mocked(consultarEstoqueDoMaterial).mockReset()
  vi.mocked(pesquisarLotes)
    .mockReset()
    .mockResolvedValue(pagina([lote()]))
})

describe('EstoqueMaterialPage: estoque mínimo', () => {
  it('CA-01, CA-11: define o mínimo digitado com milhar e decimal, com a versão lida, e a tela mostra o valor novo', async () => {
    montar({ versaoDoMaterial: 3 })
    expect(await screen.findByText('Não definido')).toBeInTheDocument()
    await abrir('Definir mínimo')
    vi.mocked(consultarEstoqueDoMaterial).mockResolvedValue(
      posicaoEstoque({ estoqueMinimo: 1500.5, abaixoDoMinimo: true, versaoDoMaterial: 4 }),
    )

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
    vi.mocked(consultarEstoqueDoMaterial).mockResolvedValue(posicaoEstoque({ estoqueMinimo: 700, versaoDoMaterial: 2 }))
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
  it('CA-15: avisa que não conta como saldo e pede ao servidor só os lotes que formam o indisponível', async () => {
    vi.mocked(pesquisarLotes).mockImplementation(async ({ indisponiveis }) =>
      pagina([
        indisponiveis
          ? lote({ id: '2', numeroLote: 'BLOQUEADO-1', status: 'BLOQUEADO', saldo: 30 })
          : lote({ numeroLote: 'LIVRE' }),
      ]),
    )
    montar({ saldoIndisponivel: 50, estoqueMinimo: 100 })

    expect(await screen.findByRole('alert')).toHaveTextContent(
      '50 kg em lotes bloqueados ou vencidos. Essa quantidade não conta como saldo nem entra na comparação com o mínimo.',
    )
    await screen.findByText('LIVRE')
    await userEvent.click(screen.getByRole('button', { name: 'Ver esses lotes' }))

    expect(screen.getByRole('region', { name: 'Lotes do material' })).toHaveFocus()
    expect(await screen.findByText('BLOQUEADO-1')).toBeInTheDocument()
    expect(screen.queryByText('LIVRE')).not.toBeInTheDocument()
    expect(pesquisarLotes).toHaveBeenLastCalledWith({ materialId: 'm-2', indisponiveis: true, pagina: 0, tamanho: 25 })
  })

  it('CA-15: sem saldo indisponível, o aviso não aparece', async () => {
    montar({ estoqueMinimo: 100 })

    await screen.findByText('LOTE-A1')
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
  })
})

describe('EstoqueMaterialPage: lotes paginados no servidor', () => {
  const consultado = () => vi.mocked(pesquisarLotes).mock.lastCall![0]

  it('pede só a posição deste material e a primeira página dos disponíveis', async () => {
    vi.mocked(pesquisarLotes).mockResolvedValue(pagina([lote()], { total: 60, totalPaginas: 3 }))
    montar({ totalDeLotes: 80 })

    expect(await screen.findByText('60 de 80 lotes')).toBeInTheDocument()
    expect(consultarEstoqueDoMaterial).toHaveBeenCalledExactlyOnceWith('m-2')
    expect(pesquisarLotes).toHaveBeenCalledExactlyOnceWith({
      materialId: 'm-2',
      status: 'DISPONIVEL',
      pagina: 0,
      tamanho: 25,
    })
  })

  it('digitar vira uma consulta só, e volta para a primeira página', async () => {
    vi.mocked(pesquisarLotes).mockResolvedValue(pagina([lote()], { total: 60, totalPaginas: 3 }))
    montar()
    await userEvent.click(await screen.findByRole('button', { name: 'Próxima página' }))
    await waitFor(() => expect(consultado()).toMatchObject({ pagina: 1 }))

    await userEvent.type(screen.getByPlaceholderText(/Buscar por lote/), ' NF-9 ')

    await waitFor(() => expect(consultado()).toMatchObject({ busca: 'NF-9', pagina: 0 }))
    const buscas = vi.mocked(pesquisarLotes).mock.calls.map(([filtro]) => filtro.busca)
    expect(buscas.filter(Boolean)).toEqual(['NF-9'])
  })

  it('"Ver esses lotes" limpa a busca sem consultar com o texto antigo', async () => {
    montar({ saldoIndisponivel: 50 })
    await userEvent.type(await screen.findByPlaceholderText(/Buscar por lote/), 'NF-9')
    await waitFor(() => expect(consultado()).toMatchObject({ busca: 'NF-9' }))

    await userEvent.click(screen.getByRole('button', { name: 'Ver esses lotes' }))

    await waitFor(() => expect(consultado()).toMatchObject({ indisponiveis: true }))
    const indisponiveis = vi.mocked(pesquisarLotes).mock.calls.filter(([filtro]) => filtro.indisponiveis)
    expect(indisponiveis.map(([filtro]) => filtro.busca)).toEqual([undefined])
  })

  it('se a página pedida deixou de existir, vai para a última', async () => {
    vi.mocked(pesquisarLotes).mockImplementation(async ({ pagina: pedida }) =>
      pedida === 2
        ? pagina<ReturnType<typeof lote>>([], { pagina: 2, total: 30, totalPaginas: 2 })
        : pagina([lote()], { total: pedida === 0 ? 60 : 30, totalPaginas: pedida === 0 ? 3 : 2 }),
    )
    montar()

    await userEvent.click(await screen.findByRole('button', { name: 'Última página' }))

    expect(await screen.findByText(/página 2 de 2/)).toBeInTheDocument()
    expect(screen.getByText('LOTE-A1')).toBeInTheDocument()
  })

  it.each([
    [0, 'Este material ainda não teve entrada.'],
    [4, 'Nenhum lote atende aos filtros.'],
  ])('sem linhas e com %i lotes no total, explica o motivo', async (totalDeLotes, mensagem) => {
    vi.mocked(pesquisarLotes).mockResolvedValue(pagina<ReturnType<typeof lote>>([], { totalPaginas: 0 }))
    montar({ totalDeLotes })

    expect(await screen.findByText(mensagem)).toBeInTheDocument()
  })

  it('a falha nos lotes não esconde a posição do material', async () => {
    vi.mocked(pesquisarLotes).mockRejectedValue(erroHttp(500))
    montar()

    expect(await screen.findByText('Não foi possível carregar os lotes.')).toBeInTheDocument()
    expect(screen.getByText('750 kg')).toBeInTheDocument()
  })
})
