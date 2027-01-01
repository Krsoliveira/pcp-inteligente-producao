import { createTheme } from '@mui/material/styles'
import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { consultarConsumoDeOrdens } from '../api/relatorios'
import { erroHttp } from '../test/erros'
import { renderizarTela } from '../test/renderizar'
import { baixarArquivo } from '../utils/baixarArquivo'
import { baixarCsv } from '../utils/csv'
import { montarPdf } from '../utils/pdf'
import type { LinhaDeConsumoDeOrdem, Permissao, RelatorioConsumoDeOrdens } from '../types'
import { RelatorioConsumoOrdensPage, periodoLongoDemais } from './RelatorioConsumoOrdensPage'

vi.mock('../api/layoutsDeRelatorio', () => ({ listarLayouts: vi.fn().mockResolvedValue([]) }))
vi.mock('../utils/baixarArquivo', () => ({ baixarArquivo: vi.fn() }))
vi.mock('../utils/pdf', () => ({ montarPdf: vi.fn() }))
vi.mock('../utils/csv', async (original) => ({
  ...(await original<typeof import('../utils/csv')>()),
  baixarCsv: vi.fn(),
}))
vi.mock('../api/relatorios', () => ({ consultarConsumoDeOrdens: vi.fn() }))

const consultarMock = vi.mocked(consultarConsumoDeOrdens)
const ROTA = '/relatorios/consumo-de-ordens'

const linha = (extras: Partial<LinhaDeConsumoDeOrdem>): LinhaDeConsumoDeOrdem => ({
  ordemId: 'o1',
  ordemCodigo: 'OP-2026-0001',
  fimPlanejado: '2026-09-10',
  produtoCodigo: '103000002',
  produtoDescricao: 'Redutor de velocidade R50',
  componenteCodigo: '105000004',
  componenteDescricao: 'Carcaça usinada',
  unidadeDeMedida: 'un',
  quantidadePlanejada: 20,
  quantidadeConsumida: 20,
  desvio: 0,
  desvioPercentual: 0,
  ...extras,
})

// A ordem 1 tem 3 componentes (a ordem se repete); a ordem 2 tem 1.
const RELATORIO: RelatorioConsumoDeOrdens = {
  de: '2026-09-01',
  ate: '2026-09-30',
  totalDeOrdens: 2,
  linhas: [
    linha({}),
    linha({
      componenteCodigo: '110000002',
      componenteDescricao: 'Chapa de aço',
      unidadeDeMedida: 'kg',
      quantidadePlanejada: 25,
      quantidadeConsumida: 26,
      desvio: 1,
      desvioPercentual: 4,
    }),
    linha({
      componenteCodigo: '110000007',
      componenteDescricao: 'Parafuso M8',
      quantidadePlanejada: 40,
      quantidadeConsumida: 38,
      desvio: -2,
      desvioPercentual: -5,
    }),
    linha({ ordemId: 'o2', ordemCodigo: 'OP-2026-0002', fimPlanejado: '2026-09-20' }),
  ],
}

function montar(url = ROTA, permissoes?: Permissao[]) {
  return renderizarTela(<RelatorioConsumoOrdensPage />, { rotas: [url], padrao: ROTA, permissoes })
}

describe('RelatorioConsumoOrdensPage: exportar CSV', () => {
  const botao = () => screen.getByRole('button', { name: 'Exportar CSV' })
  const linhasDoArquivo = () => vi.mocked(baixarCsv).mock.calls[0][1].replace('\uFEFF', '').trimEnd().split('\r\n')

  beforeEach(() => {
    vi.mocked(baixarCsv).mockReset()
    consultarMock.mockReset().mockResolvedValue(RELATORIO)
  })

  it('exporta as linhas da tela, com a unidade e o percentual em colunas próprias', async () => {
    montar(`${ROTA}?de=2026-09-01&ate=2026-09-30`)
    await screen.findByText('Chapa de aço')

    await userEvent.click(botao())

    expect(baixarCsv).toHaveBeenCalledWith('consumo-de-ordens_2026-09-01_2026-09-30.csv', expect.any(String))
    const linhas = linhasDoArquivo()
    expect(linhas).toHaveLength(5)
    expect(linhas[0]).toBe(
      'Ordem;Fim planejado;Código do produto;Produto;Código do componente;Componente;Unidade;Planejado;Consumido;Desvio;Desvio (%)',
    )
    expect(linhas[2]).toBe(
      'OP-2026-0001;10/09/2026;103.000.002;Redutor de velocidade R50;110.000.002;Chapa de aço;kg;25;26;1;4',
    )
    expect(linhas[3]).toContain(';40;38;-2;-5')
  })

  it('exporta o relatório inteiro, e não só a página visível', async () => {
    const muitas = Array.from({ length: 120 }, (_, i) => linha({ ordemId: `o${i}`, ordemCodigo: `OP-${i}` }))
    consultarMock.mockResolvedValue({ ...RELATORIO, linhas: muitas })
    montar(`${ROTA}?de=2026-09-01&ate=2026-09-30`)
    await screen.findByText('OP-0')

    await userEvent.click(botao())

    expect(screen.queryByText('OP-119')).not.toBeInTheDocument()
    expect(linhasDoArquivo()).toHaveLength(121)
  })

  it('respeita a ordenação da tabela', async () => {
    montar(`${ROTA}?de=2026-09-01&ate=2026-09-30`)
    await screen.findByText('Chapa de aço')

    await userEvent.click(screen.getByRole('button', { name: /ordenar.*consumido/i }))
    await userEvent.click(botao())

    expect(
      linhasDoArquivo()
        .slice(1)
        .map((l) => l.split(';')[8]),
    ).toEqual(['20', '20', '26', '38'])
  })

  it('item consumido sem estar planejado diz isso no lugar do percentual; sem consumo, fica vazio', async () => {
    consultarMock.mockResolvedValue({
      ...RELATORIO,
      linhas: [
        linha({ quantidadePlanejada: 0, quantidadeConsumida: 3.5, desvio: 3.5, desvioPercentual: null }),
        linha({ ordemId: 'o2', quantidadeConsumida: null, desvio: null, desvioPercentual: null }),
      ],
    })
    montar(`${ROTA}?de=2026-09-01&ate=2026-09-30`)
    await screen.findByText('Não planejado')

    await userEvent.click(botao())

    expect(linhasDoArquivo()[1]).toMatch(/;0;3,5;3,5;Não planejado$/)
    expect(linhasDoArquivo()[2]).toMatch(/;20;;;$/)
  })

  it('sem período ou sem linhas, o botão fica desabilitado', async () => {
    const { unmount } = montar()
    expect(botao()).toBeDisabled()
    unmount()

    consultarMock.mockResolvedValue({ ...RELATORIO, totalDeOrdens: 0, linhas: [] })
    montar(`${ROTA}?de=2026-09-01&ate=2026-09-30`)
    await screen.findByText('Nenhuma ordem concluída neste período')
    expect(botao()).toBeDisabled()
  })
})

describe('periodoLongoDemais', () => {
  it('366 dias inclusive é o limite', () => {
    expect(periodoLongoDemais('2026-01-01', '2027-01-01')).toBe(false) // 366 dias contando as duas pontas
    expect(periodoLongoDemais('2026-01-01', '2027-01-02')).toBe(true)
    expect(periodoLongoDemais('', '2027-01-02')).toBe(false)
  })
})

describe('RelatorioConsumoOrdensPage', () => {
  beforeEach(() => {
    consultarMock.mockReset()
    consultarMock.mockResolvedValue(RELATORIO)
  })

  it('sem período na URL pede para escolher o período e não consulta o servidor', () => {
    montar()

    expect(screen.getByText('Escolha o período')).toBeInTheDocument()
    expect(consultarMock).not.toHaveBeenCalled()
  })

  it('consulta o servidor com o período da URL e mostra uma linha por ordem e componente, repetindo a ordem', async () => {
    montar(`${ROTA}?de=2026-09-01&ate=2026-09-30`)

    await screen.findByText('Chapa de aço')

    expect(consultarMock).toHaveBeenCalledWith('2026-09-01', '2026-09-30', undefined)
    expect(screen.getAllByText('OP-2026-0001')).toHaveLength(3) // ordem 1: três componentes, três linhas
    expect(screen.getAllByText('OP-2026-0002')).toHaveLength(1)
    expect(screen.getByText('4 linhas de 2 ordens concluídas')).toBeInTheDocument()
  })

  it('mostra planejado, consumido e desvio de cada componente, com o código formatado', async () => {
    montar(`${ROTA}?de=2026-09-01&ate=2026-09-30`)
    const linhaDaChapa = within((await screen.findByText('Chapa de aço')).closest('tr') as HTMLElement)

    expect(linhaDaChapa.getByText('110.000.002')).toBeInTheDocument()
    expect(linhaDaChapa.getByText('25 kg')).toBeInTheDocument() // planejado, com a unidade
    expect(linhaDaChapa.getByText('26 kg')).toBeInTheDocument() // consumido (a soma dos lotes)
    expect(linhaDaChapa.getByText('1 kg')).toBeInTheDocument() // desvio
    expect(within(screen.getByText('Parafuso M8').closest('tr') as HTMLElement).getByText('-2 un')).toBeInTheDocument()
  })

  it('o desvio é colorido: acima do planejado em vermelho, abaixo em laranja, sem desvio em cinza', async () => {
    // Regressão da migração para o MUI 9: o `color` calculado na Typography deixou de pintar o texto.
    const { palette } = createTheme()
    montar(`${ROTA}?de=2026-09-01&ate=2026-09-30`)
    const desvioDe = async (componente: string, texto: string) =>
      within((await screen.findAllByText(componente))[0].closest('tr') as HTMLElement).getByText(texto)

    expect(await desvioDe('Chapa de aço', '1 kg')).toHaveStyle({ color: palette.error.main })
    expect(await desvioDe('Parafuso M8', '-2 un')).toHaveStyle({ color: palette.warning.main })
    expect(await desvioDe('Carcaça usinada', '0 un')).toHaveStyle({ color: palette.text.secondary })
  })

  it('o código da ordem abre a ordem para quem pode vê-la', async () => {
    montar(`${ROTA}?de=2026-09-01&ate=2026-09-30`)

    expect((await screen.findAllByRole('link', { name: 'OP-2026-0002' }))[0]).toHaveAttribute('href', '/ordens/o2')
  })

  it('sem ORDEM_VISUALIZAR o código da ordem não vira link', async () => {
    montar(`${ROTA}?de=2026-09-01&ate=2026-09-30`, ['RELATORIO_CONSUMO_VISUALIZAR'])

    await screen.findByText('Chapa de aço')

    expect(screen.queryByRole('link', { name: 'OP-2026-0002' })).not.toBeInTheDocument()
  })

  it('Pesquisar coloca o período na URL e consulta o servidor', async () => {
    montar()

    await userEvent.type(screen.getByLabelText('Fim planejado de'), '2026-09-01')
    await userEvent.type(screen.getByLabelText('até'), '2026-09-30')
    await userEvent.click(screen.getByRole('button', { name: 'Pesquisar' }))

    await screen.findByText('Chapa de aço')
    expect(screen.getByTestId('rota')).toHaveTextContent('de=2026-09-01&ate=2026-09-30')
    expect(consultarMock).toHaveBeenCalledWith('2026-09-01', '2026-09-30', undefined)
  })

  it('período invertido avisa e não consulta', async () => {
    montar()

    await userEvent.type(screen.getByLabelText('Fim planejado de'), '2026-09-30')
    await userEvent.type(screen.getByLabelText('até'), '2026-09-01')
    await userEvent.click(screen.getByRole('button', { name: 'Pesquisar' }))

    expect((await screen.findAllByText(/não pode ser anterior ao início/)).length).toBeGreaterThan(0)
    expect(consultarMock).not.toHaveBeenCalled()
  })

  it('período maior que 366 dias avisa e não consulta', async () => {
    montar()

    await userEvent.type(screen.getByLabelText('Fim planejado de'), '2025-01-01')
    await userEvent.type(screen.getByLabelText('até'), '2026-09-01')
    await userEvent.click(screen.getByRole('button', { name: 'Pesquisar' }))

    expect(await screen.findByText('O período pode ter no máximo 366 dias.')).toBeInTheDocument()
    expect(consultarMock).not.toHaveBeenCalled()
  })

  it('data inválida na URL é ignorada', () => {
    montar(`${ROTA}?de=ontem&ate=hoje`)

    expect(screen.getByText('Escolha o período')).toBeInTheDocument()
    expect(consultarMock).not.toHaveBeenCalled()
  })

  it('mostra o desvio em % com sinal, e o item sem planejado por extenso', async () => {
    consultarMock.mockResolvedValue({
      ...RELATORIO,
      linhas: [
        ...RELATORIO.linhas,
        linha({
          componenteCodigo: '110000009',
          componenteDescricao: 'Graxa',
          quantidadePlanejada: 0,
          quantidadeConsumida: 3,
          desvio: 3,
          desvioPercentual: null,
        }),
      ],
    })
    montar(`${ROTA}?de=2026-09-01&ate=2026-09-30`)
    const linhaDe = (texto: string) => within(screen.getByText(texto).closest('tr') as HTMLElement)
    await screen.findByText('Graxa')

    expect(linhaDe('Chapa de aço').getByText('+4%')).toBeInTheDocument()
    expect(linhaDe('Parafuso M8').getByText('-5%')).toBeInTheDocument()
    expect(linhaDe('Graxa').getByText('Não planejado')).toBeInTheDocument()

    await userEvent.click(screen.getByRole('button', { name: 'Ordenar Desvio' }))
    await userEvent.click(screen.getByRole('button', { name: 'Ordenar Desvio' }))
    const primeiras = screen
      .getAllByRole('row')
      .slice(1, 3)
      .map((r) => r.textContent)
    expect(primeiras[0]).toContain('Graxa') // decrescente: o não planejado é o maior desvio
    expect(primeiras[1]).toContain('Chapa de aço')
  })

  it('o desvio mínimo digitado com vírgula vai para a URL e para o servidor', async () => {
    montar(`${ROTA}?de=2026-09-01&ate=2026-09-30`)
    await screen.findByText('Chapa de aço')

    await userEvent.type(screen.getByLabelText('Desvio mínimo (%)'), '7,5')
    await userEvent.click(screen.getByRole('button', { name: 'Pesquisar' }))

    await waitFor(() => expect(consultarMock).toHaveBeenLastCalledWith('2026-09-01', '2026-09-30', 7.5))
    expect(screen.getByTestId('rota')).toHaveTextContent('desvioMinimo=7.5')
    expect(screen.getByLabelText('Desvio mínimo (%)')).toHaveValue('7,5')
  })

  it('desvio mínimo inválido avisa no campo e não consulta', async () => {
    montar(`${ROTA}?de=2026-09-01&ate=2026-09-30`)
    await screen.findByText('Chapa de aço')
    consultarMock.mockClear()

    await userEvent.type(screen.getByLabelText('Desvio mínimo (%)'), '1.000')
    await userEvent.click(screen.getByRole('button', { name: 'Pesquisar' }))

    expect(screen.getByText('Use um número de 0 a 1000, como 7,5.')).toBeInTheDocument()
    expect(consultarMock).not.toHaveBeenCalled()
  })

  it('sem desvio do tamanho pedido, a mensagem fala do desvio, não de falta de ordens', async () => {
    consultarMock.mockResolvedValue({ de: '2026-09-01', ate: '2026-09-30', totalDeOrdens: 0, linhas: [] })
    montar(`${ROTA}?de=2026-09-01&ate=2026-09-30&desvioMinimo=5`)

    expect(await screen.findByText('Nenhum desvio deste tamanho no período')).toBeInTheDocument()
  })

  it('período sem ordens concluídas explica em vez de mostrar uma tabela vazia', async () => {
    consultarMock.mockResolvedValue({ de: '2026-09-01', ate: '2026-09-30', totalDeOrdens: 0, linhas: [] })
    montar(`${ROTA}?de=2026-09-01&ate=2026-09-30`)

    expect(await screen.findByText('Nenhuma ordem concluída neste período')).toBeInTheDocument()
  })

  it('mostra o motivo quando o servidor recusa (ex.: relatório grande demais)', async () => {
    consultarMock.mockRejectedValue(erroHttp(422, { detail: 'O relatório passa de 5000 linhas; reduza o período.' }))
    montar(`${ROTA}?de=2026-09-01&ate=2026-09-30`)

    expect(await screen.findByText('O relatório passa de 5000 linhas; reduza o período.')).toBeInTheDocument()
  })

  describe('em páginas', () => {
    const TOTAL = 60
    const desvioDaLinha = (i: number) => (i === TOTAL ? 99 : 0)
    const muitasLinhas = Array.from({ length: TOTAL }, (_, i) =>
      linha({
        ordemId: `o${i + 1}`,
        ordemCodigo: `FA-${String(i + 1).padStart(3, '0')}`,
        desvio: desvioDaLinha(i + 1),
        desvioPercentual: desvioDaLinha(i + 1),
      }),
    )
    const ordensNaTela = () =>
      screen
        .getAllByRole('row')
        .slice(1)
        .map((r) => within(r).getAllByRole('cell')[0].textContent)
    const abrir = async () => {
      consultarMock.mockResolvedValue({ ...RELATORIO, totalDeOrdens: TOTAL, linhas: muitasLinhas })
      montar(`${ROTA}?de=2026-09-01&ate=2026-09-30`)
      await screen.findByText('FA-001')
    }
    const irParaAUltima = async () => {
      await userEvent.click(screen.getByRole('button', { name: 'Última página' }))
      expect(ordensNaTela()).toHaveLength(10)
    }

    it('desenha só 25 linhas e mantém os totais do período', async () => {
      await abrir()

      expect(ordensNaTela()).toHaveLength(25)
      expect(screen.getByText('60 linhas de 60 ordens concluídas')).toBeInTheDocument()
      expect(screen.getByText(/^60 linhas no relatório/)).toBeInTheDocument()
      expect(screen.getByText('1–25 de 60 · página 1 de 3')).toBeInTheDocument()
    })

    it('ordenar vale para o relatório inteiro e volta à primeira página', async () => {
      await abrir()
      await irParaAUltima()

      await userEvent.click(screen.getByRole('button', { name: 'Ordenar Desvio' }))
      expect(ordensNaTela()[0]).toBe('FA-001')
      await irParaAUltima()
      await userEvent.click(screen.getByRole('button', { name: 'Ordenar Desvio' }))

      expect(ordensNaTela()).toHaveLength(25)
      expect(ordensNaTela()[0]).toBe('FA-060') // estava na última página
    })

    it('filtrar por coluna procura em todas as páginas, e limpar volta à primeira', async () => {
      await abrir()
      await irParaAUltima()

      await userEvent.click(screen.getByRole('button', { name: 'Filtrar Ordem' }))
      await userEvent.type(screen.getByLabelText('Texto do filtro de Ordem'), 'FA-03')
      await userEvent.keyboard('{Escape}')

      expect(await screen.findByText(/^Mostrando 10 de 60 linhas do relatório/)).toBeInTheDocument()
      expect(screen.getByText('FA-030')).toBeInTheDocument()
      await userEvent.click(screen.getByRole('button', { name: 'Limpar filtros das colunas' }))
      expect(screen.getByText('1–25 de 60 · página 1 de 3')).toBeInTheDocument()
    })

    it('uma nova pesquisa volta à primeira página', async () => {
      await abrir()
      await irParaAUltima()

      await userEvent.type(screen.getByLabelText('Desvio mínimo (%)'), '0')
      await userEvent.click(screen.getByRole('button', { name: 'Pesquisar' }))

      await waitFor(() => expect(consultarMock).toHaveBeenLastCalledWith('2026-09-01', '2026-09-30', 0))
      expect(await screen.findByText('1–25 de 60 · página 1 de 3')).toBeInTheDocument()
    })
  })

  it('Limpar tira o período da URL e volta ao pedido de escolha', async () => {
    montar(`${ROTA}?de=2026-09-01&ate=2026-09-30`)
    await screen.findByText('Chapa de aço')

    await userEvent.click(screen.getByRole('button', { name: 'Limpar' }))

    await waitFor(() => expect(screen.getByText('Escolha o período')).toBeInTheDocument())
    expect(screen.getByTestId('rota')).not.toHaveTextContent('de=')
  })
})

describe('RelatorioConsumoOrdensPage: exportar PDF', () => {
  beforeEach(() => {
    vi.mocked(baixarArquivo).mockReset()
    vi.mocked(montarPdf).mockReset()
    consultarMock.mockReset().mockResolvedValue(RELATORIO)
  })

  it('CA-01, CA-04: leva as linhas filtradas e ordenadas da tela, com os filtros descritos', async () => {
    montar(`${ROTA}?de=2026-09-01&ate=2026-09-30&desvioMinimo=2.5`)
    await screen.findByText('Chapa de aço')
    await userEvent.click(screen.getByRole('button', { name: 'Ordenar Consumido' }))
    await userEvent.click(screen.getByRole('button', { name: 'Filtrar Ordem' }))
    await userEvent.type(screen.getByLabelText('Texto do filtro de Ordem'), '0001{Escape}')
    await userEvent.click(await screen.findByRole('button', { name: 'Exportar PDF' }))
    await userEvent.click(await screen.findByRole('button', { name: 'Gerar PDF' }))

    await waitFor(() => expect(baixarArquivo).toHaveBeenCalledTimes(1))
    expect(vi.mocked(baixarArquivo).mock.calls[0][0]).toBe('consumo-de-ordens_2026-09-01_2026-09-30.pdf')
    const { titulo, filtros, colunas, linhas } = vi.mocked(montarPdf).mock.calls[0][0]
    expect(titulo).toBe('Consumo de ordens')
    expect(filtros).toEqual([
      'Fim planejado de 01/09/2026 a 30/09/2026',
      'Desvio mínimo de 2,5%',
      'Ordem contém "0001"',
    ])
    expect(colunas).toHaveLength(11)
    expect(linhas.map((l) => l[8])).toEqual(['20', '26', '38'])
  })

  it('sem período, o botão fica desabilitado', () => {
    montar()
    expect(screen.getByRole('button', { name: 'Exportar PDF' })).toBeDisabled()
  })
})
