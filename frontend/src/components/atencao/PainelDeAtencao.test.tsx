import { screen, within } from '@testing-library/react'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { pesquisarLotes } from '../../api/lotes'
import { pesquisarOrdens } from '../../api/ordens'
import { consultarConsumoDeOrdens } from '../../api/relatorios'
import { LotesResultadosPage } from '../../pages/LotesResultadosPage'
import { OrdensResultadosPage } from '../../pages/OrdensResultadosPage'
import { RelatorioConsumoOrdensPage } from '../../pages/RelatorioConsumoOrdensPage'
import { erroHttp } from '../../test/erros'
import { lote, ordem, pagina } from '../../test/fabricas'
import { renderizarTela } from '../../test/renderizar'
import type { LinhaDeConsumoDeOrdem, Permissao } from '../../types'
import { diaDaquiA } from '../../utils/formatacao'
import { PainelDeAtencao } from './PainelDeAtencao'

vi.mock('../../api/ordens', async (importarOriginal) => ({
  ...(await importarOriginal<typeof import('../../api/ordens')>()),
  pesquisarOrdens: vi.fn(),
}))
vi.mock('../../api/lotes', () => ({ pesquisarLotes: vi.fn() }))
vi.mock('../../api/relatorios', () => ({ consultarConsumoDeOrdens: vi.fn() }))

const linha = (
  codigo: string,
  desvioPercentual: number | null,
  desvio = desvioPercentual ?? 3,
): LinhaDeConsumoDeOrdem => ({
  ordemId: codigo,
  ordemCodigo: codigo,
  fimPlanejado: diaDaquiA(-5),
  produtoCodigo: '103000001',
  produtoDescricao: 'Viga',
  componenteCodigo: '110000001',
  componenteDescricao: 'Chapa',
  unidadeDeMedida: 'kg',
  quantidadePlanejada: desvioPercentual === null ? 0 : 100,
  quantidadeConsumida: 100 + desvio,
  desvio,
  desvioPercentual,
})
const relatorio = (linhas: LinhaDeConsumoDeOrdem[]) => ({ de: '', ate: '', totalDeOrdens: linhas.length, linhas })

const montar = (permissoes?: Permissao[]) => renderizarTela(<PainelDeAtencao />, { permissoes })
const bloco = (nome: RegExp) => screen.findByRole('region', { name: nome })

describe('PainelDeAtencao', () => {
  beforeEach(() => {
    vi.mocked(pesquisarOrdens)
      .mockReset()
      .mockResolvedValue(
        pagina([ordem({ id: 'o-9', codigo: 'OP-9', centroDeTrabalho: 'Soldagem', fimPlanejado: diaDaquiA(-40) })], {
          total: 34,
        }),
      )
    vi.mocked(pesquisarLotes)
      .mockReset()
      .mockResolvedValue(
        pagina([lote({ id: 'lt-5', numeroLote: 'COLA-5', materialDescricao: 'Cola', dataValidade: diaDaquiA(5) })], {
          total: 6,
        }),
      )
    vi.mocked(consultarConsumoDeOrdens)
      .mockReset()
      .mockResolvedValue(relatorio([linha('OP-1', 5), linha('OP-2', -8), linha('OP-3', null)]))
  })

  it('ordens: o total do servidor, os dias de atraso e o link da ordem', async () => {
    montar()
    const ordens = within(await bloco(/^Ordens atrasadas \(34\)/))

    expect(ordens.getByRole('link', { name: 'OP-9' })).toHaveAttribute('href', '/ordens/o-9')
    expect(ordens.getByText('Soldagem')).toBeInTheDocument()
    expect(ordens.getByText('40 dias')).toBeInTheDocument()
  })

  it('um lote que vence em 5 dias aparece com o material e o prazo', async () => {
    montar()
    const lotes = within(await bloco(/^Lotes vencendo \(6\)/))

    expect(lotes.getByRole('link', { name: 'COLA-5' })).toHaveAttribute('href', '/lotes/lt-5')
    expect(lotes.getByText('Cola')).toBeInTheDocument()
    expect(lotes.getByText('Vence em 5 dias')).toBeInTheDocument()
  })

  it('consumos: do maior desvio para o menor, para mais ou para menos, com o não planejado no topo', async () => {
    montar()
    const consumos = within(await bloco(/^Consumos com desvio \(3\)/))

    expect(consumos.getAllByRole('listitem').map((li) => li.textContent)).toEqual([
      'OP-3ChapaNão planejado',
      'OP-2Chapa-8%',
      'OP-1Chapa+5%',
    ])
  })

  it('mostra só 5 consumos, mas conta todos', async () => {
    vi.mocked(consultarConsumoDeOrdens).mockResolvedValue(
      relatorio([5, 6, 7, 8, 9, 10, 11].map((p) => linha(`OP-${p}`, p))),
    )
    montar()

    const consumos = within(await bloco(/^Consumos com desvio \(7\)/))
    expect(consumos.getAllByRole('listitem')).toHaveLength(5)
    expect(consumos.queryByText('OP-6')).not.toBeInTheDocument()
  })

  describe('a lista aberta usa o mesmo filtro do painel, e por isso tem o mesmo total', () => {
    const destino = async (titulo: string) => {
      const { unmount } = montar()
      const href = (await screen.findByRole('link', { name: `Ver a lista completa: ${titulo}` })).getAttribute('href')!
      unmount()
      return href
    }
    /** O que decide quais registros entram: sem página, tamanho, ordem nem filtros vazios. */
    const filtro = (chamada: object) =>
      Object.fromEntries(
        Object.entries(chamada).filter(
          ([chave, valor]) => valor !== undefined && !['pagina', 'tamanho', 'ordenacao'].includes(chave),
        ),
      )

    it('ordens atrasadas', async () => {
      const href = await destino('Ordens atrasadas')
      renderizarTela(<OrdensResultadosPage />, { rotas: [href], padrao: '/ordens/resultados' })

      expect(await screen.findByText('34 ordens encontradas')).toBeInTheDocument()
      const [doPainel, daLista] = vi.mocked(pesquisarOrdens).mock.calls.map(([f]) => filtro(f))
      expect(daLista).toEqual(doPainel)
    })

    it('lotes vencendo', async () => {
      const href = await destino('Lotes vencendo')
      renderizarTela(<LotesResultadosPage />, { rotas: [href], padrao: '/lotes/resultados' })

      expect(await screen.findByText('6 lotes encontrados')).toBeInTheDocument()
      const [doPainel, daLista] = vi.mocked(pesquisarLotes).mock.calls.map(([f]) => filtro(f))
      expect(daLista).toEqual(doPainel)
    })

    it('consumos com desvio', async () => {
      const href = await destino('Consumos com desvio')
      renderizarTela(<RelatorioConsumoOrdensPage />, { rotas: [href], padrao: '/relatorios/consumo-de-ordens' })

      expect(await screen.findByText('3 linhas de 3 ordens concluídas')).toBeInTheDocument()
      const [doPainel, daLista] = vi.mocked(consultarConsumoDeOrdens).mock.calls
      expect(daLista).toEqual(doPainel)
      expect(doPainel).toEqual([diaDaquiA(-30), diaDaquiA(0), 5])
    })
  })

  it('cada bloco só aparece, e só consulta, para quem pode abrir a lista', async () => {
    montar(['DASHBOARD_VISUALIZAR', 'RELATORIO_CONSUMO_VISUALIZAR'])
    const consumos = within(await bloco(/^Consumos com desvio \(3\)/))

    expect(screen.queryByText(/^Ordens atrasadas/)).not.toBeInTheDocument()
    expect(screen.queryByText(/^Lotes vencendo/)).not.toBeInTheDocument()
    expect(pesquisarOrdens).not.toHaveBeenCalled()
    expect(pesquisarLotes).not.toHaveBeenCalled()
    expect(consumos.getByText('OP-1')).toBeInTheDocument()
    expect(consumos.queryByRole('link', { name: 'OP-1' })).not.toBeInTheDocument() // não pode ver a ordem
  })

  it('sem nenhuma das permissões o painel não aparece', () => {
    montar(['DASHBOARD_VISUALIZAR'])

    expect(screen.queryByText('Precisa de atenção')).not.toBeInTheDocument()
  })

  it('sem casos, diz que está tudo certo em vez de mostrar uma lista vazia', async () => {
    vi.mocked(pesquisarLotes).mockResolvedValue(pagina([]))
    montar()

    expect(await screen.findByText('Nenhum lote vence nos próximos 30 dias.')).toBeInTheDocument()
    expect(screen.queryByRole('link', { name: /lista completa: Lotes/ })).not.toBeInTheDocument()
  })

  it('a falha de um bloco não derruba os outros nem parece "nenhum caso"', async () => {
    vi.mocked(pesquisarLotes).mockRejectedValue(erroHttp(503))
    montar()

    expect(await within(await bloco(/^Lotes vencendo$/)).findByRole('alert')).toBeInTheDocument()
    expect(await bloco(/^Ordens atrasadas \(34\)/)).toBeInTheDocument()
  })
})
