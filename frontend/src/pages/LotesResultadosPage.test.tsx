import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { pesquisarLotes } from '../api/lotes'
import { erroHttp } from '../test/erros'
import { lote, pagina } from '../test/fabricas'
import { renderizarTela } from '../test/renderizar'
import { LotesResultadosPage } from './LotesResultadosPage'

vi.mock('../api/lotes', () => ({ pesquisarLotes: vi.fn() }))

const pesquisarMock = vi.mocked(pesquisarLotes)
const ROTA = '/lotes/resultados'

const lotes = [
  lote({ id: 'lt-1', numeroLote: 'ACO-1', materialCodigo: '110000001', materialDescricao: 'Aço inox' }),
  lote({ id: 'lt-2', numeroLote: 'COLA-1', materialCodigo: '110000002', materialDescricao: 'Cola', status: 'BLOQUEADO' }),
]

const montar = (url = ROTA) => renderizarTela(<LotesResultadosPage />, { rotas: [url], padrao: ROTA })

describe('LotesResultadosPage', () => {
  beforeEach(() => {
    pesquisarMock.mockReset()
    pesquisarMock.mockResolvedValue(pagina(lotes))
  })

  it('mostra cada lote com o material, o status e o link do detalhe', async () => {
    montar()

    expect(await screen.findByRole('link', { name: 'ACO-1' })).toHaveAttribute('href', '/lotes/lt-1')
    expect(screen.getByText('110.000.001')).toHaveTextContent('110.000.001 · Aço inox')
    expect(screen.getByText('Bloqueado')).toBeInTheDocument()
    expect(screen.getByText('2 lotes cadastrados')).toBeInTheDocument()
  })

  it('consulta o servidor com os filtros da URL e ignora status inválido', async () => {
    montar(`${ROTA}?busca=aco&status=QUALQUER&vencendo=true&pagina=1`)

    await screen.findByText('2 lotes encontrados')

    expect(pesquisarMock).toHaveBeenCalledWith({ busca: 'aco', status: undefined, vencendo: true, pagina: 1, tamanho: 25 })
    expect(screen.getByRole('switch', { name: 'Vencendo em até 30 dias' })).toBeChecked()
  })

  it('ligar "Vencendo" aplica na hora, com o texto já digitado, e volta à primeira página', async () => {
    montar(`${ROTA}?pagina=1`)
    await screen.findByRole('link', { name: 'COLA-1' })

    await userEvent.type(screen.getByLabelText('Número do lote'), 'aco')
    await userEvent.click(screen.getByRole('switch', { name: 'Vencendo em até 30 dias' }))

    await waitFor(() => expect(pesquisarMock).toHaveBeenLastCalledWith(
      { busca: 'aco', status: undefined, vencendo: true, pagina: 0, tamanho: 25 }))
  })

  it('mantém a ordem do servidor até a pessoa pedir outra', async () => {
    pesquisarMock.mockResolvedValue(pagina([...lotes].reverse()))
    montar(`${ROTA}?vencendo=true`)
    await screen.findByRole('link', { name: 'ACO-1' })
    const numeros = () => screen.getAllByRole('link', { name: /-1$/ }).map((l) => l.textContent)

    expect(numeros()).toEqual(['COLA-1', 'ACO-1'])
    await userEvent.click(screen.getByRole('button', { name: 'Ordenar Lote' }))
    expect(numeros()).toEqual(['ACO-1', 'COLA-1'])
  })

  it('Limpar tira todos os filtros', async () => {
    montar(`${ROTA}?busca=aco&status=BLOQUEADO&vencendo=true`)
    await screen.findByText('2 lotes encontrados')

    await userEvent.click(screen.getByRole('button', { name: 'Limpar' }))

    await screen.findByText('2 lotes cadastrados')
    expect(screen.getByTestId('rota')).not.toHaveTextContent('?')
  })

  it('distingue filtro sem resultado de falha ao carregar', async () => {
    pesquisarMock.mockResolvedValue(pagina([]))
    const { unmount } = montar(`${ROTA}?vencendo=true`)
    expect(await screen.findByText('Nenhum lote encontrado com os filtros')).toBeInTheDocument()
    unmount()

    pesquisarMock.mockRejectedValue(erroHttp(503))
    montar()
    expect(await screen.findByRole('alert')).toBeInTheDocument()
    expect(screen.queryByText('Nenhum lote cadastrado')).not.toBeInTheDocument()
  })
})
