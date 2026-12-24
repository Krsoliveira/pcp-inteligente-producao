import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { compararListasTecnicas, listarListasTecnicas } from '../api/listasTecnicas'
import { listarMateriais } from '../api/materiais'
import { erroHttp } from '../test/erros'
import { listaTecnica, material } from '../test/fabricas'
import { renderizarTela } from '../test/renderizar'
import type { ComparacaoDeVersoes } from '../types'
import { ListaTecnicaComparacaoPage } from './ListaTecnicaComparacaoPage'

vi.mock('../api/listasTecnicas', () => ({ compararListasTecnicas: vi.fn(), listarListasTecnicas: vi.fn() }))
vi.mock('../api/materiais', () => ({ listarMateriais: vi.fn() }))

const compararMock = vi.mocked(compararListasTecnicas)
const ROTA = '/listas-tecnicas/comparar'

const versaoA = {
  id: 'l-1',
  listaId: 'lista-1',
  numeroLista: 'LT-0001',
  materialId: 'm-1',
  versao: 'v1',
  quantidadeBase: 1,
  status: 'ATIVA' as const,
}
const versaoB = {
  id: 'l-2',
  listaId: 'lista-1',
  numeroLista: 'LT-0001',
  materialId: 'm-1',
  versao: 'v2',
  quantidadeBase: 1,
  status: 'EM_REVISAO' as const,
}

const comDiferencas: ComparacaoDeVersoes = {
  versaoA,
  versaoB,
  temDiferencas: true,
  alterados: [{ materialComponenteId: 'm-2', quantidadeA: 2.5, unidadeA: 'kg', quantidadeB: 3, unidadeB: 'kg' }],
  adicionados: [{ materialComponenteId: 'm-3', quantidadeA: null, unidadeA: null, quantidadeB: 8, unidadeB: 'un' }],
  removidos: [{ materialComponenteId: 'm-4', quantidadeA: 1, unidadeA: 'l', quantidadeB: null, unidadeB: null }],
  iguais: [{ materialComponenteId: 'm-5', quantidadeA: 4, unidadeA: 'un', quantidadeB: 4, unidadeB: 'un' }],
}

function montar(url = `${ROTA}?a=l-1&b=l-2`) {
  return renderizarTela(<ListaTecnicaComparacaoPage />, { rotas: [url], padrao: ROTA })
}

describe('ListaTecnicaComparacaoPage', () => {
  beforeEach(() => {
    compararMock.mockReset()
    compararMock.mockResolvedValue(comDiferencas)
    vi.mocked(listarListasTecnicas).mockResolvedValue([
      listaTecnica({ id: 'l-1', versao: 'v1' }),
      listaTecnica({ id: 'l-2', versao: 'v2' }),
      listaTecnica({ id: 'l-3', versao: 'v3' }),
    ])
    vi.mocked(listarMateriais).mockResolvedValue([
      material({ id: 'm-1', codigo: '103000001', descricao: 'Viga metálica' }),
      material({ id: 'm-2', codigo: '110000001', descricao: 'Aço inox', tipo: 'MATERIA_PRIMA', unidadeDeMedida: 'kg' }),
      material({ id: 'm-3', codigo: '110000002', descricao: 'Parafuso', tipo: 'MATERIA_PRIMA', unidadeDeMedida: 'un' }),
      material({ id: 'm-4', codigo: '110000003', descricao: 'Tinta', tipo: 'MATERIA_PRIMA', unidadeDeMedida: 'l' }),
      material({ id: 'm-5', codigo: '110000004', descricao: 'Arruela', tipo: 'MATERIA_PRIMA', unidadeDeMedida: 'un' }),
    ])
  })

  it('versões com a mesma base não mostram o aviso de bases diferentes', async () => {
    montar()
    await screen.findByText('103.000.001 — Viga metálica')

    expect(screen.queryByText(/usam bases diferentes/)).not.toBeInTheDocument()
  })

  it('versões com bases diferentes avisam que a comparação é por unidade produzida', async () => {
    compararMock.mockResolvedValue({ ...comDiferencas, versaoB: { ...versaoB, quantidadeBase: 100 } })
    montar()

    const aviso = await screen.findByText(/usam bases diferentes/)

    expect(aviso).toHaveTextContent('a v1 vale para 1 e a v2 para 100')
    expect(aviso).toHaveTextContent('por unidade produzida')
  })

  it('compara as versões que estão na URL e mostra o produto', async () => {
    montar()

    expect(await screen.findByText('103.000.001 — Viga metálica')).toBeInTheDocument()
    expect(compararMock).toHaveBeenCalledWith('l-1', 'l-2')
  })

  it('mostra cada componente com a situação e as quantidades das duas versões', async () => {
    montar()

    const linha = (descricao: string) => within(screen.getByText(descricao).closest('tr') as HTMLElement)
    await screen.findByText('Aço inox')

    expect(linha('Aço inox').getByText('Alterado')).toBeInTheDocument()
    expect(linha('Aço inox').getByText('2,5 kg')).toBeInTheDocument()
    expect(linha('Aço inox').getByText('3 kg')).toBeInTheDocument()
    expect(linha('Parafuso').getByText('Adicionado em B')).toBeInTheDocument()
    expect(linha('Parafuso').getByText('8 un')).toBeInTheDocument()
    expect(linha('Parafuso').getByText('—')).toBeInTheDocument()
    expect(linha('Tinta').getByText('Removido em B')).toBeInTheDocument()
    expect(linha('Arruela').getByText('Igual')).toBeInTheDocument()
  })

  it('resume quantos componentes mudaram', async () => {
    montar()

    expect(await screen.findByText('1 alterado')).toBeInTheDocument()
    expect(screen.getByText('1 adicionado')).toBeInTheDocument()
    expect(screen.getByText('1 removido')).toBeInTheDocument()
    expect(screen.getByText('1 igual')).toBeInTheDocument()
  })

  it('usa o plural quando há mais de um ou nenhum', async () => {
    compararMock.mockResolvedValue({
      ...comDiferencas,
      alterados: [comDiferencas.alterados[0], { ...comDiferencas.alterados[0], materialComponenteId: 'm-3' }],
      adicionados: [],
    })
    montar()

    expect(await screen.findByText('2 alterados')).toBeInTheDocument()
    expect(screen.getByText('0 adicionados')).toBeInTheDocument()
  })

  it('as diferenças vêm antes do que não mudou', async () => {
    montar()
    await screen.findByText('Aço inox')

    const situacoes = screen
      .getAllByRole('row')
      .slice(1)
      .map((r) => within(r).getAllByRole('cell')[0].textContent)

    expect(situacoes).toEqual(['Alterado', 'Adicionado em B', 'Removido em B', 'Igual'])
  })

  it('avisa quando as versões são idênticas', async () => {
    compararMock.mockResolvedValue({
      ...comDiferencas,
      temDiferencas: false,
      alterados: [],
      adicionados: [],
      removidos: [],
    })
    montar()

    expect(await screen.findByText(/têm os mesmos componentes e quantidades/i)).toBeInTheDocument()
  })

  it('trocar a versão B atualiza a URL e compara de novo', async () => {
    montar()
    await screen.findByText('Aço inox')

    await userEvent.click(screen.getByRole('combobox', { name: 'Versão B' }))
    await userEvent.click(screen.getByRole('option', { name: 'v3' }))

    await waitFor(() => expect(screen.getByTestId('rota')).toHaveTextContent(`${ROTA}?a=l-1&b=l-3`))
    expect(compararMock).toHaveBeenLastCalledWith('l-1', 'l-3')
  })

  it('escolher na Versão A a versão que está em B inverte a comparação em vez de dar erro', async () => {
    montar()
    await screen.findByText('Aço inox')

    await userEvent.click(screen.getByRole('combobox', { name: 'Versão A' }))
    await userEvent.click(screen.getByRole('option', { name: 'v2' }))

    await waitFor(() => expect(screen.getByTestId('rota')).toHaveTextContent(`${ROTA}?a=l-2&b=l-1`))
    expect(compararMock).toHaveBeenLastCalledWith('l-2', 'l-1')
    expect(compararMock).not.toHaveBeenCalledWith('l-2', 'l-2')
  })

  it('escolher na Versão B a versão que está em A também inverte', async () => {
    montar()
    await screen.findByText('Aço inox')

    await userEvent.click(screen.getByRole('combobox', { name: 'Versão B' }))
    await userEvent.click(screen.getByRole('option', { name: 'v1' }))

    await waitFor(() => expect(screen.getByTestId('rota')).toHaveTextContent(`${ROTA}?a=l-2&b=l-1`))
    expect(compararMock).not.toHaveBeenCalledWith('l-1', 'l-1')
  })

  it('o botão Inverter troca as versões A e B', async () => {
    montar()
    await screen.findByText('Aço inox')

    await userEvent.click(screen.getByRole('button', { name: 'Inverter versões' }))

    await waitFor(() => expect(screen.getByTestId('rota')).toHaveTextContent(`${ROTA}?a=l-2&b=l-1`))
    expect(compararMock).toHaveBeenLastCalledWith('l-2', 'l-1')
  })

  it('se a nova comparação falhar, os seletores continuam na tela para escolher outra versão', async () => {
    montar()
    await screen.findByText('Aço inox')
    compararMock.mockRejectedValueOnce(
      erroHttp(422, { detail: 'Só é possível comparar versões da mesma lista técnica.' }),
    )

    await userEvent.click(screen.getByRole('combobox', { name: 'Versão B' }))
    await userEvent.click(screen.getByRole('option', { name: 'v3' }))

    expect(await screen.findByText('Só é possível comparar versões da mesma lista técnica.')).toBeInTheDocument()
    expect(screen.getByRole('combobox', { name: 'Versão A' })).toBeInTheDocument()
    expect(screen.getByRole('combobox', { name: 'Versão B' })).toBeInTheDocument()
  })

  it('mostra o motivo quando o sistema recusa a comparação (listas diferentes)', async () => {
    compararMock.mockRejectedValue(erroHttp(422, { detail: 'Só é possível comparar versões da mesma lista técnica.' }))
    montar()

    expect(await screen.findByText('Só é possível comparar versões da mesma lista técnica.')).toBeInTheDocument()
  })

  it('sem versões na URL orienta o usuário e não consulta o sistema', async () => {
    montar(ROTA)

    expect(await screen.findByText(/use "Comparar" em uma das outras versões/i)).toBeInTheDocument()
    expect(compararMock).not.toHaveBeenCalled()
  })
})

describe('ListaTecnicaComparacaoPage: mais de duas versões (#231)', () => {
  const versaoDe = (n: number, sobrescritas = {}) => ({ ...versaoA, id: `l-${n}`, versao: `v${n}`, ...sobrescritas })
  const igual = { materialComponenteId: 'm-5', quantidadeA: 4, unidadeA: 'un', quantidadeB: 4, unidadeB: 'un' }
  const acoCom = (quantidadeB: number) => ({
    materialComponenteId: 'm-2',
    quantidadeA: 2.5,
    unidadeA: 'kg',
    quantidadeB,
    unidadeB: 'kg',
  })
  const vazia = { temDiferencas: true, alterados: [], adicionados: [], removidos: [], iguais: [] }

  /** v2 altera o aço; v3 mantém o aço e adiciona o parafuso; as demais são iguais à v1. */
  function respostaPara(a: string, b: string): ComparacaoDeVersoes {
    const n = Number(b.slice(2))
    const base = { ...vazia, versaoA: versaoDe(Number(a.slice(2))), versaoB: versaoDe(n) }
    if (n === 2) return { ...base, alterados: [acoCom(3)], iguais: [igual] }
    if (n === 3) return { ...base, adicionados: comDiferencas.adicionados, iguais: [igual, acoCom(2.5)] }
    return { ...base, temDiferencas: false, iguais: [igual, acoCom(2.5)] }
  }

  beforeEach(() => {
    compararMock.mockReset()
    compararMock.mockImplementation(async (a, b) => respostaPara(a, b))
    vi.mocked(listarListasTecnicas).mockResolvedValue(
      [1, 2, 3, 4, 5, 6].map((n) => listaTecnica({ id: `l-${n}`, versao: `v${n}` })),
    )
    vi.mocked(listarMateriais).mockResolvedValue([
      material({ id: 'm-1', codigo: '103000001', descricao: 'Viga metálica' }),
      material({ id: 'm-2', codigo: '110000001', descricao: 'Aço inox', tipo: 'MATERIA_PRIMA' }),
      material({ id: 'm-3', codigo: '110000002', descricao: 'Parafuso', tipo: 'MATERIA_PRIMA' }),
      material({ id: 'm-5', codigo: '110000004', descricao: 'Arruela', tipo: 'MATERIA_PRIMA' }),
    ])
  })

  const celulas = (descricao: string) =>
    within(screen.getByText(descricao).closest('tr') as HTMLElement)
      .getAllByRole('cell')
      .slice(2)
      .map((c) => c.textContent)
  const cabecalhos = () =>
    screen
      .getAllByRole('columnheader')
      .slice(2)
      .map((c) => c.textContent)

  it('compara cada versão com a primeira e marca só a célula que muda', async () => {
    montar(`${ROTA}?a=l-1&b=l-2&mais=l-3`)
    await screen.findByRole('columnheader', { name: /Versão v3/ })
    await screen.findByRole('columnheader', { name: /Versão v2/ })

    expect(compararMock.mock.calls).toEqual(
      expect.arrayContaining([
        ['l-1', 'l-2'],
        ['l-1', 'l-3'],
      ]),
    )
    expect(compararMock).toHaveBeenCalledTimes(2)
    expect(cabecalhos()).toEqual([
      expect.stringContaining('Versão v1 (referência)'),
      expect.stringContaining('Versão v2'),
      expect.stringContaining('Versão v3'),
    ])
    expect(celulas('Aço inox')).toEqual(['2,5 kg', '3 kgAlterado', '2,5 kg'])
    expect(celulas('Parafuso')).toEqual(['—', '—', '8 unAdicionado'])
    expect(celulas('Arruela')).toEqual(['4 un', '4 un', '4 un'])
    expect(screen.getByText('2 componentes mudam')).toBeInTheDocument()
    expect(screen.getByText('1 igual em todas')).toBeInTheDocument()
  })

  it('componente que não existe em uma versão aparece como removido nela, e as linhas que mudam vêm antes', async () => {
    compararMock.mockImplementation(async (a, b) => ({
      ...respostaPara(a, 'l-4'),
      versaoB: versaoDe(Number(b.slice(2))),
      ...(b === 'l-3' && { iguais: [igual], removidos: [{ ...acoCom(0), quantidadeB: null, unidadeB: null }] }),
    }))
    montar(`${ROTA}?a=l-1&b=l-2&mais=l-3`)
    await screen.findByText('Removido')

    expect(celulas('Aço inox')).toEqual(['2,5 kg', '2,5 kg', '—Removido'])
    expect(screen.getAllByRole('row')[1]).toHaveTextContent('Aço inox')
  })

  it('"Adicionar versão" põe a próxima versão livre na URL e some ao chegar em cinco', async () => {
    montar(`${ROTA}?a=l-1&b=l-2`)

    for (const versao of ['v3', 'v4', 'v5']) {
      await userEvent.click(await screen.findByRole('button', { name: 'Adicionar versão' }))
      await screen.findByRole('columnheader', { name: new RegExp(`Versão ${versao}`) })
    }

    expect(cabecalhos()).toHaveLength(5)
    expect(new URLSearchParams(screen.getByTestId('rota').textContent?.split('?')[1]).get('mais')).toBe('l-3,l-4,l-5')
    expect(screen.queryByRole('button', { name: 'Adicionar versão' })).not.toBeInTheDocument()
  })

  it('tirar a versão extra volta à comparação de duas', async () => {
    montar(`${ROTA}?a=l-1&b=l-2&mais=l-3`)

    await userEvent.click(await screen.findByRole('button', { name: 'Tirar a versão v3 da comparação' }))

    await waitFor(() => expect(screen.getByTestId('rota')).toHaveTextContent(`${ROTA}?a=l-1&b=l-2`))
    expect(screen.getByTestId('rota')).not.toHaveTextContent('mais')
    expect(await screen.findByRole('columnheader', { name: 'Situação' })).toBeInTheDocument()
  })

  it('escolher como referência uma versão que já está na tela troca as duas de lugar', async () => {
    montar(`${ROTA}?a=l-1&b=l-2&mais=l-3`)
    await screen.findByRole('columnheader', { name: /Versão v3/ })

    await userEvent.click(screen.getByRole('combobox', { name: 'Versão A' }))
    await userEvent.click(screen.getByRole('option', { name: 'v3' }))

    await waitFor(() => expect(screen.getByTestId('rota')).toHaveTextContent(`${ROTA}?a=l-3&b=l-2&mais=l-1`))
    await waitFor(() => expect(cabecalhos()).toHaveLength(3))
    expect(cabecalhos()[0]).toContain('Versão v3 (referência)')
    expect(compararMock).not.toHaveBeenCalledWith('l-3', 'l-3')
  })

  it('se uma versão falhar, diz qual e mantém as outras na tela', async () => {
    compararMock.mockImplementation(async (a, b) => {
      if (b === 'l-3') throw erroHttp(404, { detail: 'Lista técnica não encontrada.' })
      return respostaPara(a, b)
    })
    montar(`${ROTA}?a=l-1&b=l-2&mais=l-3,l-4`)

    expect(await screen.findByText('Versão v3: Lista técnica não encontrada.')).toBeInTheDocument()
    expect(await screen.findByRole('columnheader', { name: /Versão v4/ })).toBeInTheDocument()
    expect(cabecalhos()).toHaveLength(3)
  })

  it('link com versões repetidas ou acima do limite é aparado, sem consulta a mais', async () => {
    montar(`${ROTA}?a=l-1&b=l-2&mais=l-1,l-2,l-3,l-3,l-4,l-5,l-6`)
    await screen.findByRole('columnheader', { name: /Versão v5/ })

    expect(compararMock).toHaveBeenCalledTimes(4)
    expect(compararMock).not.toHaveBeenCalledWith('l-1', 'l-6')
  })

  it('avisa quando alguma versão usa outra base e quando todas são iguais', async () => {
    compararMock.mockImplementation(async (a, b) => ({
      ...respostaPara(a, 'l-4'),
      versaoB: versaoDe(Number(b.slice(2)), { quantidadeBase: b === 'l-3' ? 100 : 1 }),
    }))
    montar(`${ROTA}?a=l-1&b=l-2&mais=l-3`)

    expect(await screen.findByText(/v1 vale para 1, v2 vale para 1, v3 vale para 100/)).toBeInTheDocument()
    expect(screen.getByText(/v1, v2, v3 têm os mesmos componentes/)).toBeInTheDocument()
  })
})
