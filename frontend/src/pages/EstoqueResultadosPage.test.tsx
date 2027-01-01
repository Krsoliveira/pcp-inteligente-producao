import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { consultarResumoEstoque, pesquisarEstoque } from '../api/estoque'
import { erroHttp } from '../test/erros'
import { pagina, posicaoEstoque } from '../test/fabricas'
import { renderizarTela } from '../test/renderizar'
import { baixarArquivo } from '../utils/baixarArquivo'
import { baixarCsv } from '../utils/csv'
import { montarPdf } from '../utils/pdf'
import { EstoqueResultadosPage } from './EstoqueResultadosPage'

vi.mock('../api/layoutsDeRelatorio', () => ({ listarLayouts: vi.fn().mockResolvedValue([]) }))
vi.mock('../utils/baixarArquivo', () => ({ baixarArquivo: vi.fn() }))
vi.mock('../utils/pdf', () => ({ montarPdf: vi.fn() }))
vi.mock('../utils/csv', async (original) => ({
  ...(await original<typeof import('../utils/csv')>()),
  baixarCsv: vi.fn(),
}))
vi.mock('../api/estoque', () => ({ pesquisarEstoque: vi.fn(), consultarResumoEstoque: vi.fn() }))

const pesquisarMock = vi.mocked(pesquisarEstoque)
const ROTA = '/estoque/resultados'

const posicoes = [
  posicaoEstoque({ materialId: 'm-2', codigo: '110000001', descricao: 'Aço inox', saldoDisponivel: 750 }),
  posicaoEstoque({
    materialId: 'm-3',
    codigo: '110000002',
    descricao: 'Alumínio',
    saldoDisponivel: 0,
    lotesDisponiveis: 0,
  }),
]

function montar(url = ROTA) {
  return renderizarTela(<EstoqueResultadosPage />, { rotas: [url], padrao: ROTA })
}

describe('EstoqueResultadosPage', () => {
  beforeEach(() => {
    pesquisarMock.mockReset()
    pesquisarMock.mockResolvedValue(pagina(posicoes, { total: 2 }))
    vi.mocked(consultarResumoEstoque).mockResolvedValue({
      totalMateriais: 2,
      materiaisVencendo: 0,
      materiasPrimasSemSaldo: 1,
      materiaisAbaixoDoMinimo: 0,
    })
  })

  it('um só resultado fica no singular, no total e no resumo da tabela', async () => {
    pesquisarMock.mockResolvedValue(pagina([posicoes[0]], { total: 1 }))
    montar(`${ROTA}?busca=aço`)

    expect(await screen.findByText('1 material encontrado · saldo calculado a partir dos lotes')).toBeInTheDocument()
    expect(screen.getByText(/^1 linha nesta página/)).toBeInTheDocument()
  })

  it('o resumo da tabela é anunciado ao leitor de tela quando o resultado muda', async () => {
    montar()

    expect(await screen.findByRole('status')).toHaveTextContent(/^2 linhas nesta página/)
  })

  it('cada material abre por um link de verdade, sem depender do mouse', async () => {
    montar()

    expect(await screen.findByRole('link', { name: '110.000.001' })).toHaveAttribute('href', '/estoque/m-2')
  })

  it('consulta o servidor com os filtros e a página da URL', async () => {
    montar(`${ROTA}?busca=aço&tipo=MATERIA_PRIMA&somenteComSaldo=true&pagina=2&tamanho=50`)

    await screen.findByText('Aço inox')

    expect(pesquisarMock).toHaveBeenCalledWith({
      busca: 'aço',
      tipo: 'MATERIA_PRIMA',
      somenteComSaldo: true,
      pagina: 2,
      tamanho: 50,
    })
  })

  it('ignora um tipo inválido e trata "só com saldo" ausente como desligado', async () => {
    montar(`${ROTA}?tipo=INEXISTENTE`)

    await screen.findByText('Aço inox')

    expect(pesquisarMock).toHaveBeenCalledWith({
      busca: undefined,
      tipo: undefined,
      somenteComSaldo: undefined,
      pagina: 0,
      tamanho: 25,
    })
  })

  it('mostra código formatado, saldo com unidade e o alerta de matéria-prima sem saldo', async () => {
    montar()

    expect(await screen.findByText('110.000.001')).toBeInTheDocument()
    expect(screen.getByText('750 kg')).toBeInTheDocument()
    expect(await screen.findByText(/1 matéria-prima está sem saldo disponível/i)).toBeInTheDocument()
  })

  it('ligar "Só com saldo" já aplica o filtro, sem apertar Pesquisar', async () => {
    montar()
    await screen.findByText('Aço inox')

    await userEvent.click(screen.getByRole('switch', { name: 'Só com saldo' }))

    await waitFor(() => expect(screen.getByTestId('rota')).toHaveTextContent(`${ROTA}?somenteComSaldo=true`))
    await waitFor(() =>
      expect(pesquisarMock).toHaveBeenLastCalledWith(expect.objectContaining({ somenteComSaldo: true })),
    )
  })

  it('ligar "Abaixo do mínimo" aplica na hora e mantém os outros filtros; Limpar o desliga', async () => {
    montar(`${ROTA}?somenteComSaldo=true`)
    await screen.findByText('Aço inox')

    await userEvent.click(screen.getByRole('switch', { name: 'Abaixo do mínimo' }))
    await waitFor(() =>
      expect(pesquisarMock).toHaveBeenLastCalledWith(
        expect.objectContaining({ somenteComSaldo: true, abaixoDoMinimo: true }),
      ),
    )

    await userEvent.click(await screen.findByRole('button', { name: 'Limpar' }))
    await waitFor(() => expect(screen.getByTestId('rota')).not.toHaveTextContent('abaixoDoMinimo'))
    expect(screen.getByRole('switch', { name: 'Abaixo do mínimo' })).not.toBeChecked()
  })

  it('CA-13: mostra o mínimo e diz em texto quem está abaixo dele', async () => {
    pesquisarMock.mockResolvedValue(
      pagina(
        [
          posicaoEstoque({ descricao: 'Arame', estoqueMinimo: 900, abaixoDoMinimo: true }),
          posicaoEstoque({ materialId: 'm-3', codigo: '110000002', descricao: 'Chapa', estoqueMinimo: 100 }),
        ],
        { total: 2 },
      ),
    )
    montar()

    expect(await screen.findByRole('row', { name: /Arame.*900 kg.*Abaixo do mínimo/ })).toBeInTheDocument()
    const chapa = screen.getByRole('row', { name: /Chapa/ })
    expect(chapa).toHaveTextContent('100 kg')
    expect(chapa).not.toHaveTextContent('Abaixo do mínimo')
  })

  it('desligar "Só com saldo" já tira o filtro', async () => {
    montar(`${ROTA}?somenteComSaldo=true`)
    await screen.findByText('Aço inox')

    await userEvent.click(screen.getByRole('switch', { name: 'Só com saldo' }))

    await waitFor(() => expect(screen.getByTestId('rota')).not.toHaveTextContent('somenteComSaldo'))
    await waitFor(() =>
      expect(pesquisarMock).toHaveBeenLastCalledWith(expect.objectContaining({ somenteComSaldo: undefined })),
    )
  })

  it('ao ligar "Só com saldo" o texto já digitado também é aplicado', async () => {
    montar()
    await screen.findByText('Aço inox')

    await userEvent.type(screen.getByLabelText('Código ou descrição'), 'aço')
    await userEvent.click(screen.getByRole('switch', { name: 'Só com saldo' }))

    await waitFor(() =>
      expect(screen.getByTestId('rota')).toHaveTextContent(`${ROTA}?busca=a%C3%A7o&somenteComSaldo=true`),
    )
  })

  it('ordena as linhas da página pelo saldo disponível, sem consultar de novo', async () => {
    montar()
    await screen.findByText('Aço inox')
    const consultasAntes = pesquisarMock.mock.calls.length

    await userEvent.click(screen.getByRole('button', { name: 'Ordenar Disponível' }))

    expect(screen.getAllByText(/^(Aço inox|Alumínio)$/).map((c) => c.textContent)).toEqual(['Alumínio', 'Aço inox'])
    expect(pesquisarMock.mock.calls.length).toBe(consultasAntes)
  })

  it('limpa os filtros da URL', async () => {
    montar(`${ROTA}?busca=aço&somenteComSaldo=true`)
    await screen.findByText('Aço inox')

    await userEvent.click(screen.getByRole('button', { name: 'Limpar' }))

    await waitFor(() => expect(screen.getByTestId('rota')).toHaveTextContent(ROTA))
    expect(screen.getByTestId('rota')).not.toHaveTextContent('busca')
    expect(screen.getByRole('switch', { name: 'Só com saldo' })).not.toBeChecked()
  })

  it('mostra uma mensagem quando nenhum material atende aos filtros', async () => {
    pesquisarMock.mockResolvedValue(pagina([], { total: 0 }))
    montar(`${ROTA}?busca=zzz`)

    expect(await screen.findByText('Nenhum material encontrado com os filtros')).toBeInTheDocument()
  })
})

describe('EstoqueResultadosPage: exportar CSV', () => {
  const muitas = Array.from({ length: 150 }, (_, i) =>
    posicaoEstoque({
      materialId: `m-${i}`,
      codigo: String(110000001 + i),
      descricao: i % 2 ? `Chapa ${i}` : `Tubo ${i}`,
      saldoDisponivel: 1000 - i,
    }),
  )
  const botao = () => screen.findByRole('button', { name: 'Exportar CSV' })
  const linhasDoArquivo = () => vi.mocked(baixarCsv).mock.calls[0][1].trimEnd().split('\r\n').slice(1)

  beforeEach(() => {
    vi.mocked(baixarCsv).mockReset()
    vi.mocked(consultarResumoEstoque).mockResolvedValue({
      totalMateriais: 150,
      materiaisVencendo: 0,
      materiasPrimasSemSaldo: 0,
      materiaisAbaixoDoMinimo: 0,
    })
    pesquisarMock
      .mockReset()
      .mockImplementation(async ({ pagina: n = 0, tamanho = 25 }) =>
        pagina(muitas.slice(n * tamanho, (n + 1) * tamanho), { total: muitas.length }),
      )
  })

  it('traz todas as páginas da pesquisa, com os mesmos filtros enviados ao servidor', async () => {
    montar(`${ROTA}?busca=aço&somenteComSaldo=true`)
    await screen.findByText('Tubo 0')

    await userEvent.click(await botao())

    await waitFor(() => expect(baixarCsv).toHaveBeenCalledTimes(1))
    expect(vi.mocked(baixarCsv).mock.calls[0][0]).toMatch(/^estoque_\d{4}-\d{2}-\d{2}\.csv$/)
    expect(linhasDoArquivo()).toHaveLength(150)
    expect(pesquisarMock).toHaveBeenLastCalledWith({
      busca: 'aço',
      tipo: undefined,
      somenteComSaldo: true,
      pagina: 1,
      tamanho: 100,
    })
  })

  it('CA-14: leva o filtro "Abaixo do mínimo" e traz o mínimo de cada material', async () => {
    pesquisarMock.mockResolvedValue(
      pagina([posicaoEstoque({ saldoDisponivel: 80, estoqueMinimo: 100.5, abaixoDoMinimo: true })], { total: 1 }),
    )
    montar(`${ROTA}?abaixoDoMinimo=true`)

    await userEvent.click(await botao())

    await waitFor(() => expect(baixarCsv).toHaveBeenCalled())
    expect(pesquisarMock).toHaveBeenLastCalledWith(expect.objectContaining({ abaixoDoMinimo: true, tamanho: 100 }))
    expect(vi.mocked(baixarCsv).mock.calls[0][1]).toContain(';Disponível;Mínimo;Lotes;')
    expect(linhasDoArquivo()[0]).toContain(';80;100,5;')
  })

  it('unidade em coluna própria, número com vírgula e datas que o Excel reconhece; sem data, vazio', async () => {
    pesquisarMock.mockResolvedValue(
      pagina(
        [
          posicaoEstoque({
            codigo: '110000001',
            descricao: 'Aço',
            tipo: 'MATERIA_PRIMA',
            unidadeDeMedida: 'kg',
            saldoDisponivel: 750.5,
            lotesDisponiveis: 3,
            saldoIndisponivel: 2,
            proximoVencimento: '2027-01-15',
            ultimaEntrada: '2026-12-01T12:00:00Z',
          }),
          posicaoEstoque({ materialId: 'm-9', proximoVencimento: null, ultimaEntrada: null }),
        ],
        { total: 2 },
      ),
    )
    montar()

    await userEvent.click(await botao())

    await waitFor(() => expect(baixarCsv).toHaveBeenCalled())
    expect(linhasDoArquivo()[0]).toMatch(
      /^110\.000\.001;Aço;Matéria-prima;kg;750,5;;3;2;15\/01\/2027;01\/12\/2026 \d{2}:\d{2}$/,
    )
    expect(linhasDoArquivo()[1]).toMatch(/;;$/)
  })

  it('o filtro e a ordem das colunas valem para o resultado inteiro, e não só para a página', async () => {
    montar()
    await screen.findByText('Tubo 0')
    await userEvent.click(screen.getByRole('button', { name: 'Filtrar Descrição' }))
    await userEvent.type(screen.getByLabelText('Texto do filtro de Descrição'), 'chapa')
    await userEvent.keyboard('{Escape}')
    await userEvent.click(await screen.findByRole('button', { name: 'Ordenar Disponível' }))

    await userEvent.click(await botao())

    await waitFor(() => expect(baixarCsv).toHaveBeenCalled())
    expect(linhasDoArquivo()).toHaveLength(75)
    expect(linhasDoArquivo()[0]).toContain('Chapa 149')
  })

  it('mostra o andamento e não aceita um segundo clique enquanto exporta', async () => {
    montar()
    await screen.findByText('Tubo 0')
    let liberar = () => {}
    pesquisarMock.mockResolvedValueOnce(pagina(muitas.slice(0, 100), { total: 150 })).mockImplementationOnce(
      () =>
        new Promise((ok) => {
          liberar = () => ok(pagina(muitas.slice(100), { total: 150 }))
        }),
    )

    await userEvent.click(await botao())

    expect(await screen.findByRole('button', { name: 'Exportando… 100 de 150' })).toBeDisabled()
    liberar()
    expect(await botao()).toBeEnabled()
    expect(baixarCsv).toHaveBeenCalledTimes(1)
  })

  it('se uma página falhar, avisa, não baixa nada e deixa tentar de novo', async () => {
    montar()
    await screen.findByText('Tubo 0')
    pesquisarMock
      .mockResolvedValueOnce(pagina(muitas.slice(0, 100), { total: 150 }))
      .mockRejectedValueOnce(erroHttp(500))

    await userEvent.click(await botao())

    expect(await screen.findByRole('alert')).toHaveTextContent('O sistema está temporariamente indisponível')
    expect(baixarCsv).not.toHaveBeenCalled()
    await userEvent.click(await botao())
    await waitFor(() => expect(baixarCsv).toHaveBeenCalledTimes(1))
  })

  it('sem resultado, o botão fica desabilitado', async () => {
    pesquisarMock.mockResolvedValue(pagina([], { total: 0 }))
    montar()

    await screen.findByText('Nenhum material cadastrado')
    expect(await botao()).toBeDisabled()
  })
})

describe('EstoqueResultadosPage: exportar PDF', () => {
  const muitas = Array.from({ length: 150 }, (_, i) =>
    posicaoEstoque({ materialId: `m-${i}`, codigo: String(110000001 + i), descricao: `Tubo ${i}` }),
  )
  const gerar = async () => {
    await userEvent.click(await screen.findByRole('button', { name: 'Exportar PDF' }))
    await userEvent.click(await screen.findByRole('button', { name: 'Gerar PDF' }))
  }

  beforeEach(() => {
    vi.mocked(baixarArquivo).mockReset()
    vi.mocked(montarPdf).mockReset()
    pesquisarMock
      .mockReset()
      .mockImplementation(async ({ pagina: n = 0, tamanho = 25 }) =>
        pagina(muitas.slice(n * tamanho, (n + 1) * tamanho), { total: muitas.length }),
      )
  })

  it('CA-01, CA-04: traz todas as páginas da pesquisa, com os filtros descritos', async () => {
    montar(`${ROTA}?busca=tubo&tipo=MATERIA_PRIMA&somenteComSaldo=true&abaixoDoMinimo=true`)
    await screen.findByText('Tubo 0')
    await gerar()

    await waitFor(() => expect(baixarArquivo).toHaveBeenCalledTimes(1))
    expect(vi.mocked(baixarArquivo).mock.calls[0][0]).toMatch(/^estoque_\d{4}-\d{2}-\d{2}\.pdf$/)
    const { filtros, linhas } = vi.mocked(montarPdf).mock.calls[0][0]
    expect(filtros).toEqual([
      'Código ou descrição contém "tubo"',
      'Tipo: Matéria-prima',
      'Só com saldo',
      'Abaixo do mínimo',
    ])
    expect(linhas.map((l) => l[1])).toEqual(muitas.map((m) => m.descricao))
  })

  it('CA-06: se uma página falhar, avisa na janela e não baixa nada', async () => {
    montar()
    await screen.findByText('Tubo 0')
    pesquisarMock
      .mockResolvedValueOnce(pagina(muitas.slice(0, 100), { total: 150 }))
      .mockRejectedValueOnce(erroHttp(500))
    await gerar()

    expect(await screen.findByText(/temporariamente indisponível/)).toBeVisible()
    expect(baixarArquivo).not.toHaveBeenCalled()
  })
})
