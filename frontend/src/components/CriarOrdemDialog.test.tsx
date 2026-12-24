import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { criarOrdem } from '../api/ordens'
import { listarListasTecnicas } from '../api/listasTecnicas'
import { listarMateriais } from '../api/materiais'
import { listarTiposOrdem } from '../api/tiposOrdem'
import { pesquisarCentros } from '../api/centrosDeTrabalho'
import { erroHttp } from '../test/erros'
import { centroDeTrabalho, listaTecnica, material, ordem, pagina, TODAS_AS_PERMISSOES } from '../test/fabricas'
import { renderizarTela } from '../test/renderizar'
import type { OrdemProducao, Permissao } from '../types'
import { CriarOrdemDialog } from './CriarOrdemDialog'

vi.mock('../api/ordens', () => ({ criarOrdem: vi.fn() }))
vi.mock('../api/listasTecnicas', () => ({ listarListasTecnicas: vi.fn() }))
vi.mock('../api/materiais', () => ({ listarMateriais: vi.fn() }))
vi.mock('../api/tiposOrdem', () => ({ listarTiposOrdem: vi.fn() }))
vi.mock('../api/centrosDeTrabalho', () => ({ pesquisarCentros: vi.fn() }))

const listasMock = vi.mocked(listarListasTecnicas)
const criarMock = vi.mocked(criarOrdem)

function montar(permissoes?: Permissao[], onCriada?: (ordem: OrdemProducao) => void) {
  return renderizarTela(<CriarOrdemDialog aberto onFechar={() => {}} onCriada={onCriada} />, { permissoes })
}

async function escolherMaterial() {
  await userEvent.click(await screen.findByRole('combobox', { name: /^Material/ }))
  await userEvent.click(await screen.findByRole('option', { name: /103\.000\.001/ }))
}

async function campoCentroCarregado() {
  await waitFor(() => expect(screen.queryByText(/Carregando centros/)).not.toBeInTheDocument())
  return screen.getByRole('combobox', { name: /^Centro de trabalho/ })
}

async function preencherSemQuantidade() {
  await userEvent.click(await campoCentroCarregado())
  await userEvent.click(await screen.findByRole('option', { name: 'Montagem' }))
  await userEvent.type(screen.getByLabelText(/^Início planejado/), '2026-11-01')
  await userEvent.type(screen.getByLabelText(/^Fim planejado/), '2026-11-10')
}

async function preencherOrdem() {
  await preencherSemQuantidade()
  await userEvent.type(screen.getByLabelText(/^Quantidade/), '80')
}

beforeEach(() => {
  vi.mocked(pesquisarCentros)
    .mockReset()
    .mockResolvedValue(pagina([centroDeTrabalho(), centroDeTrabalho({ id: 'c-2', nome: 'Robô de solda' })]))
})

describe('CriarOrdemDialog: versão da lista técnica', () => {
  beforeEach(() => {
    listasMock.mockReset()
    criarMock.mockReset()
    vi.mocked(listarMateriais).mockResolvedValue([
      material({ id: 'm-1', codigo: '103000001', descricao: 'Viga metálica' }),
    ])
    vi.mocked(listarTiposOrdem).mockResolvedValue([])
  })

  it('sem TIPO_ORDEM_VISUALIZAR não pede os tipos de ordem e esconde o campo opcional', async () => {
    listasMock.mockResolvedValue([])
    montar(TODAS_AS_PERMISSOES.filter((p) => p !== 'TIPO_ORDEM_VISUALIZAR'))

    await screen.findByText('Nova ordem de produção')

    expect(listarTiposOrdem).not.toHaveBeenCalled()
    expect(screen.queryByLabelText(/Tipo de ordem/)).not.toBeInTheDocument()
  })

  it('com TIPO_ORDEM_VISUALIZAR pede os tipos e mostra o campo', async () => {
    listasMock.mockResolvedValue([])
    montar()

    expect(await screen.findByLabelText(/Tipo de ordem/)).toBeInTheDocument()
    expect(listarTiposOrdem).toHaveBeenCalled()
  })

  it('com uma só versão em uso, ela já vem selecionada', async () => {
    listasMock.mockResolvedValue([
      listaTecnica({ id: 'l-1', versao: 'v1', status: 'ATIVA' }),
      listaTecnica({ id: 'l-2', versao: 'v2', status: 'EM_REVISAO' }),
    ])
    montar()

    await escolherMaterial()

    await waitFor(() =>
      expect(screen.getByRole('combobox', { name: /Versão da lista técnica/ })).toHaveTextContent('v1'),
    )
  })

  it('versões em revisão ou obsoletas não aparecem para escolha', async () => {
    listasMock.mockResolvedValue([
      listaTecnica({ id: 'l-1', versao: 'v1', status: 'ATIVA' }),
      listaTecnica({ id: 'l-2', versao: 'v2', status: 'ATIVA' }),
      listaTecnica({ id: 'l-3', versao: 'v3', status: 'EM_REVISAO' }),
      listaTecnica({ id: 'l-4', versao: 'v0', status: 'OBSOLETA' }),
    ])
    montar()
    await escolherMaterial()

    await userEvent.click(await screen.findByRole('combobox', { name: /Versão da lista técnica/ }))

    expect(screen.getByRole('option', { name: /^v1/ })).toBeInTheDocument()
    expect(screen.getByRole('option', { name: /^v2/ })).toBeInTheDocument()
    expect(screen.queryByRole('option', { name: /^v3/ })).not.toBeInTheDocument()
    expect(screen.queryByRole('option', { name: /^v0/ })).not.toBeInTheDocument()
  })

  it('com mais de uma versão em uso nada vem selecionado e a escolha é obrigatória', async () => {
    listasMock.mockResolvedValue([
      listaTecnica({ id: 'l-1', versao: 'v1', status: 'ATIVA' }),
      listaTecnica({ id: 'l-2', versao: 'v2', status: 'ATIVA' }),
    ])
    montar()
    await escolherMaterial()
    expect(await screen.findByText(/Este material tem 2 versões em uso/)).toBeInTheDocument()
    expect(screen.getByRole('combobox', { name: /Versão da lista técnica/ })).not.toHaveTextContent('v1')
    await preencherOrdem()

    await userEvent.click(screen.getByRole('button', { name: 'Criar ordem' }))

    expect(await screen.findByRole('alert')).toHaveTextContent(/escolha qual usar nesta ordem/i)
    expect(criarMock).not.toHaveBeenCalled()
  })

  it('mostra o consumo previsto antes de criar e o refaz ao trocar a quantidade', async () => {
    const itens = [
      {
        id: 'i-1',
        materialComponenteId: 'm-2',
        quantidadePlanejada: 2,
        unidadeDeMedida: 'kg',
        componenteCodigo: '110000001',
        componenteDescricao: 'Chapa',
      },
    ]
    listasMock.mockResolvedValue([listaTecnica({ status: 'ATIVA', quantidadeBase: 1, itens })])
    montar()
    await escolherMaterial()
    expect(await screen.findByText(/O consumo previsto aparece aqui/)).toBeInTheDocument()

    await userEvent.type(screen.getByLabelText(/^Quantidade/), '1')
    const previa = screen.getByRole('table', { name: 'Consumo previsto' })
    expect(previa).toHaveTextContent('110.000.001Chapa2 kg')
    await userEvent.type(screen.getByLabelText(/^Quantidade/), '0')

    expect(previa).toHaveTextContent('20 kg')
    expect(criarMock).not.toHaveBeenCalled()
  })

  it('avisa antes de criar quando um componente arredonda para zero', async () => {
    const itens = [{ id: 'i-1', materialComponenteId: 'm-2', quantidadePlanejada: 0.0001, unidadeDeMedida: 'kg' }]
    listasMock.mockResolvedValue([listaTecnica({ status: 'ATIVA', quantidadeBase: 100, itens })])
    montar()
    await escolherMaterial()
    await screen.findByText(/O consumo previsto aparece aqui/)

    await userEvent.type(screen.getByLabelText(/^Quantidade/), '1')

    expect(screen.getByRole('alert')).toHaveTextContent(/arredonda para zero/)
  })

  it('envia a versão escolhida entre as que estão em uso', async () => {
    listasMock.mockResolvedValue([
      listaTecnica({ id: 'l-1', versao: 'v1', status: 'ATIVA' }),
      listaTecnica({ id: 'l-2', versao: 'v2', status: 'ATIVA' }),
    ])
    criarMock.mockResolvedValue({} as Awaited<ReturnType<typeof criarOrdem>>)
    montar()
    await escolherMaterial()
    await userEvent.click(await screen.findByRole('combobox', { name: /Versão da lista técnica/ }))
    await userEvent.click(await screen.findByRole('option', { name: /^v2/ }))
    await preencherOrdem()

    await userEvent.click(screen.getByRole('button', { name: 'Criar ordem' }))

    // o React Query repassa mais argumentos além do pedido; só o primeiro interessa
    await waitFor(() => expect(criarMock).toHaveBeenCalled())
    expect(criarMock.mock.calls[0][0]).toMatchObject({ materialId: 'm-1', listaTecnicaId: 'l-2' })
  })

  it('material sem versão em uso avisa e não deixa escolher', async () => {
    listasMock.mockResolvedValue([listaTecnica({ id: 'l-3', versao: 'v1', status: 'EM_REVISAO' })])
    montar()

    await escolherMaterial()

    expect(await screen.findByText('Nenhuma versão da lista técnica em uso para este material.')).toBeInTheDocument()
    expect(screen.getByRole('combobox', { name: /Versão da lista técnica/ })).toHaveAttribute('aria-disabled', 'true')
  })
})

describe('CriarOrdemDialog: tipo Conversão (ADR-0024)', () => {
  const tipo = (extras: Record<string, unknown>) => ({
    id: 't-1',
    nome: 'Produção Normal',
    descricao: null,
    cor: '#1565c0',
    sigla: 'PRD',
    siglaEditavel: false,
    conversao: false,
    criadoEm: '',
    atualizadoEm: '',
    criadoPor: '',
    atualizadoPor: '',
    ...extras,
  })

  beforeEach(() => {
    listasMock.mockReset().mockResolvedValue([])
    vi.mocked(listarMateriais).mockResolvedValue([
      material({ id: 'm-1', codigo: '103000001', descricao: 'Viga pronta', tipo: 'PRODUTO_ACABADO' }),
      material({ id: 'm-4', codigo: '105000001', descricao: 'Viga cortada', tipo: 'SEMIACABADO' }),
    ])
    vi.mocked(listarTiposOrdem).mockResolvedValue([
      tipo({}),
      tipo({ id: 't-conv', nome: 'Conversão', cor: '#6a1b9a', conversao: true }),
    ] as never)
  })

  async function escolherTipo(nome: string) {
    await userEvent.click(await screen.findByRole('combobox', { name: /Tipo de ordem/ }))
    await userEvent.click(await screen.findByRole('option', { name: nome }))
  }

  async function opcoesDeMaterial() {
    await userEvent.click(await screen.findByRole('combobox', { name: /^Material/ }))
    return screen.getAllByRole('option').map((o) => o.textContent ?? '')
  }

  it('sem o tipo Conversão, o material pode ser acabado ou semiacabado', async () => {
    montar()

    const opcoes = await opcoesDeMaterial()

    expect(opcoes).toHaveLength(2)
    expect(opcoes.join(' ')).toContain('Viga pronta')
    expect(opcoes.join(' ')).toContain('Viga cortada')
  })

  it('CA-13: avisa com que sigla o código vai começar, conforme o tipo', async () => {
    montar()
    await escolherTipo('Produção Normal')

    expect(screen.getByText(/O código é gerado/)).toHaveTextContent('começa com PRD.')
  })

  it('com o tipo Conversão, só semiacabado aparece como material (a conversão produz semiacabado)', async () => {
    montar()
    await escolherTipo('Conversão')

    const opcoes = await opcoesDeMaterial()

    expect(opcoes).toHaveLength(1)
    expect(opcoes[0]).toContain('Viga cortada')
    expect(screen.getByText('Conversão: consome produto acabado e produz semiacabado.')).toBeInTheDocument()
  })

  it('escolher Conversão depois de um produto acabado desfaz a escolha do material', async () => {
    listasMock.mockResolvedValue([])
    montar()
    await userEvent.click(await screen.findByRole('combobox', { name: /^Material/ }))
    await userEvent.click(await screen.findByRole('option', { name: /Viga pronta/ }))
    expect(screen.getByRole('combobox', { name: /^Material/ })).toHaveTextContent('Viga pronta')

    await escolherTipo('Conversão')

    await waitFor(() =>
      expect(screen.getByRole('combobox', { name: /^Material/ })).not.toHaveTextContent('Viga pronta'),
    )
  })

  it('escolher Conversão com um semiacabado já escolhido mantém o material', async () => {
    montar()
    await userEvent.click(await screen.findByRole('combobox', { name: /^Material/ }))
    await userEvent.click(await screen.findByRole('option', { name: /Viga cortada/ }))

    await escolherTipo('Conversão')

    expect(screen.getByRole('combobox', { name: /^Material/ })).toHaveTextContent('Viga cortada')
  })
})

describe('CriarOrdemDialog: quantidade', () => {
  beforeEach(() => {
    listasMock.mockReset()
    criarMock.mockReset()
    vi.mocked(listarMateriais).mockResolvedValue([
      material({ id: 'm-1', codigo: '103000001', descricao: 'Viga metálica', unidadeDeMedida: 'KG' }),
    ])
    vi.mocked(listarTiposOrdem).mockResolvedValue([])
    listasMock.mockResolvedValue([listaTecnica({ id: 'l-1', versao: 'v1', status: 'ATIVA' })])
  })

  it('apagar e digitar de novo não deixa zero à esquerda (080)', async () => {
    montar()
    const campo = await screen.findByLabelText(/^Quantidade/)

    await userEvent.type(campo, '5')
    await userEvent.clear(campo)
    await userEvent.type(campo, '80')

    expect(campo).toHaveValue('80')
  })

  it('só aceita dígitos', async () => {
    montar()
    const campo = await screen.findByLabelText(/^Quantidade/)

    await userEvent.type(campo, 'a1.5-0')

    expect(campo).toHaveValue('150')
  })

  it('mostra a unidade de medida do material escolhido ao lado da quantidade', async () => {
    montar()
    await escolherMaterial()

    expect(await screen.findByText('KG')).toBeInTheDocument()
  })

  it('sem quantidade avisa e não cria a ordem', async () => {
    montar()
    await escolherMaterial()
    await preencherSemQuantidade()

    await userEvent.click(screen.getByRole('button', { name: 'Criar ordem' }))

    expect(await screen.findByText(/Informe a quantidade/)).toBeInTheDocument()
    expect(criarMock).not.toHaveBeenCalled()
  })

  it('CA-13: não há campo de código, e a ordem criada volta com o código gerado', async () => {
    criarMock.mockResolvedValue(ordem({ codigo: 'OP-000001' }))
    const onCriada = vi.fn()
    montar(undefined, onCriada)
    await escolherMaterial()
    expect(screen.queryByLabelText(/^Código/)).not.toBeInTheDocument()
    expect(screen.getByText(/O código é gerado/)).toHaveTextContent('começa com OP.')
    await preencherOrdem()

    await userEvent.click(screen.getByRole('button', { name: 'Criar ordem' }))

    await waitFor(() => expect(onCriada).toHaveBeenCalledWith(expect.objectContaining({ codigo: 'OP-000001' })))
    expect(criarMock.mock.calls[0][0]).not.toHaveProperty('codigo')
  })

  it('envia a quantidade como número', async () => {
    criarMock.mockResolvedValue({} as Awaited<ReturnType<typeof criarOrdem>>)
    montar()
    await escolherMaterial()
    await preencherOrdem()

    await userEvent.click(screen.getByRole('button', { name: 'Criar ordem' }))

    await waitFor(() => expect(criarMock).toHaveBeenCalled())
    expect(criarMock.mock.calls[0][0]).toMatchObject({ quantidade: 80 })
  })
})

describe('CriarOrdemDialog: centro de trabalho', () => {
  beforeEach(() => {
    listasMock.mockReset().mockResolvedValue([listaTecnica({ id: 'l-1', versao: 'v1', status: 'ATIVA' })])
    criarMock.mockReset()
    vi.mocked(listarMateriais).mockResolvedValue([material()])
    vi.mocked(listarTiposOrdem).mockResolvedValue([])
  })

  it('CA-02, CA-14: oferece os centros ativos do cadastro', async () => {
    montar()
    await userEvent.click(await campoCentroCarregado())

    expect(screen.getAllByRole('option').map((o) => o.textContent)).toEqual(['Montagem', 'Robô de solda'])
    expect(pesquisarCentros).toHaveBeenCalledWith({ ativo: true, tamanho: 100 })
  })

  it('CA-14: sem nenhum centro ativo, o campo explica o motivo', async () => {
    vi.mocked(pesquisarCentros).mockResolvedValue(pagina([]))
    montar()

    expect(await screen.findByText(/Nenhum centro de trabalho ativo\. Cadastre ou reative/)).toBeInTheDocument()
    expect(screen.getByRole('combobox', { name: /^Centro de trabalho/ })).toHaveAttribute('aria-disabled', 'true')
  })

  it('falha ao carregar não diz que não há centros', async () => {
    vi.mocked(pesquisarCentros).mockRejectedValue(erroHttp(500))
    montar()

    expect(await screen.findByText(/Não foi possível carregar os centros/)).toBeInTheDocument()
    expect(screen.queryByText(/Nenhum centro/)).not.toBeInTheDocument()
  })

  it('avisa quando há mais centros do que cabem na lista', async () => {
    vi.mocked(pesquisarCentros).mockResolvedValue(
      pagina(
        Array.from({ length: 100 }, (_, i) => centroDeTrabalho({ id: `c-${i}`, nome: `Centro ${i}` })),
        { total: 130 },
      ),
    )
    montar()

    expect(await screen.findByText('Há 130 centros ativos, e só os 100 primeiros aparecem aqui.')).toBeInTheDocument()
  })

  it('centro desativado com a tela aberta: mostra o motivo, relê os centros e marca o escolhido', async () => {
    criarMock.mockRejectedValue(erroHttp(422, { detail: 'O centro de trabalho "Montagem" está desativado.' }))
    montar()
    await escolherMaterial()
    await preencherOrdem()
    vi.mocked(pesquisarCentros).mockResolvedValue(pagina([centroDeTrabalho({ id: 'c-2', nome: 'Robô de solda' })]))

    await userEvent.click(screen.getByRole('button', { name: 'Criar ordem' }))

    expect(await screen.findByText('O centro de trabalho "Montagem" está desativado.')).toBeInTheDocument()
    await waitFor(() =>
      expect(screen.getByRole('combobox', { name: /^Centro de trabalho/ })).toHaveTextContent('Montagem (inativo)'),
    )
  })
})
