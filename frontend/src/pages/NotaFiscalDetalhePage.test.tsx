import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { buscarNotaFiscal } from '../api/notasFiscais'
import { listarMateriais } from '../api/materiais'
import { lote, material, notaFiscal } from '../test/fabricas'
import { renderizarTela } from '../test/renderizar'
import { NotaFiscalDetalhePage } from './NotaFiscalDetalhePage'

vi.mock('../api/notasFiscais', () => ({ buscarNotaFiscal: vi.fn() }))
vi.mock('../api/materiais', () => ({ listarMateriais: vi.fn() }))
vi.mock('../components/HistoricoAuditoria', () => ({ HistoricoAuditoria: () => null }))

const montar = () =>
  renderizarTela(<NotaFiscalDetalhePage />, { rotas: ['/notas-fiscais/nf-1'], padrao: '/notas-fiscais/:id' })

describe('NotaFiscalDetalhePage: etiquetas', () => {
  beforeEach(() => {
    vi.mocked(buscarNotaFiscal).mockResolvedValue(
      notaFiscal({
        itens: [lote({ id: 'lt-1', numeroLote: 'ACO-1' }), lote({ id: 'lt-2', numeroLote: 'ACO-2' })],
      }),
    )
    vi.mocked(listarMateriais).mockResolvedValue([material({ id: 'm-2', codigo: '110000003', descricao: 'Aço inox' })])
  })

  it('imprime a etiqueta de todos os lotes recebidos, com o material que a nota não traz', async () => {
    montar()
    await userEvent.click(await screen.findByRole('checkbox', { name: 'Marcar todos os lotes da tela' }))
    await userEvent.click(screen.getByRole('button', { name: 'Imprimir etiquetas (2)' }))

    const janela = within(screen.getByRole('dialog', { name: 'Etiquetas de 2 lotes' }))
    expect(janela.getByText('ACO-1')).toBeInTheDocument()
    expect(janela.getByText('ACO-2')).toBeInTheDocument()
    expect(janela.getAllByText('110.000.003')).toHaveLength(2)
    expect(janela.queryByText(/Sem os dados do material/)).not.toBeInTheDocument()
  })

  it('avisa quando a etiqueta sairia sem o material', async () => {
    vi.mocked(listarMateriais).mockRejectedValue(new Error('falhou'))
    montar()
    await userEvent.click(await screen.findByRole('checkbox', { name: 'Marcar o lote ACO-1' }))
    await userEvent.click(screen.getByRole('button', { name: 'Imprimir etiquetas (1)' }))

    expect(screen.getByText(/Sem os dados do material em 1 etiqueta\./)).toBeInTheDocument()
  })
})
