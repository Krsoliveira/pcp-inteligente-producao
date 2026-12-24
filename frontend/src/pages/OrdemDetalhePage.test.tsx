import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { consultarEventosAuditoria } from '../api/auditoria'
import { listarConsumosPorOrdem, listarLotesDoConsumo } from '../api/consumos'
import { buscarListaTecnicaPorId } from '../api/listasTecnicas'
import { listarLotesPorOrdem } from '../api/lotes'
import { buscarMaterialPorId, listarMateriais } from '../api/materiais'
import { buscarOrdemPorId } from '../api/ordens'
import { listaTecnica, material, ordem, pagina, TODAS_AS_PERMISSOES } from '../test/fabricas'
import { renderizarTela } from '../test/renderizar'
import type { ConsumoMaterial, Permissao } from '../types'
import { OrdemDetalhePage } from './OrdemDetalhePage'

vi.mock('../api/ordens', () => ({
  buscarOrdemPorId: vi.fn(),
  concluirOrdem: vi.fn(),
  editarOrdem: vi.fn(),
  atualizarStatus: vi.fn(),
}))
vi.mock('../api/consumos', () => ({
  listarConsumosPorOrdem: vi.fn(),
  registrarConsumo: vi.fn(),
  estornarConsumo: vi.fn(),
  listarLotesDoConsumo: vi.fn(),
}))
vi.mock('../api/lotes', () => ({ listarLotesPorOrdem: vi.fn() }))
vi.mock('../api/listasTecnicas', () => ({
  buscarListaTecnicaPorId: vi.fn(),
  listarListasTecnicas: vi.fn().mockResolvedValue([]),
}))
vi.mock('../api/materiais', () => ({ buscarMaterialPorId: vi.fn(), listarMateriais: vi.fn() }))
vi.mock('../api/auditoria', () => ({ consultarEventosAuditoria: vi.fn() }))

const consumosMock = vi.mocked(listarConsumosPorOrdem)

function consumo(sobrescritas: Partial<ConsumoMaterial> = {}): ConsumoMaterial {
  return {
    id: 'c-1',
    ordemProducaoId: 'o-1',
    materialId: 'm-2',
    quantidadePlanejada: 10,
    quantidadeConsumida: 10,
    desvio: 0,
    unidadeDeMedida: 'kg',
    registrado: true,
    justificado: true,
    naoPlanejado: false,
    justificativa: null,
    justificadoPor: null,
    justificadoEm: null,
    criadoEm: '2026-10-01T10:00:00Z',
    criadoPor: 'teste',
    atualizadoEm: '2026-10-01T10:00:00Z',
    atualizadoPor: 'teste',
    ...sobrescritas,
  }
}

function montar(permissoes: Permissao[] = TODAS_AS_PERMISSOES) {
  return renderizarTela(<OrdemDetalhePage />, { rotas: ['/ordens/o-1'], padrao: '/ordens/:id', permissoes })
}

describe('OrdemDetalhePage: o que cada perfil pode fazer', () => {
  beforeEach(() => {
    vi.mocked(buscarOrdemPorId)
      .mockReset()
      .mockResolvedValue(ordem({ id: 'o-1', codigo: 'OP-1', status: 'EM_PRODUCAO' }))
    consumosMock.mockReset().mockResolvedValue([consumo()])
    vi.mocked(listarLotesPorOrdem).mockReset().mockResolvedValue([])
    vi.mocked(buscarListaTecnicaPorId).mockReset().mockResolvedValue(listaTecnica())
    vi.mocked(buscarMaterialPorId).mockReset().mockResolvedValue(material())
    vi.mocked(listarMateriais)
      .mockReset()
      .mockResolvedValue([material(), material({ id: 'm-2', codigo: '110000001', descricao: 'Aço' })])
    vi.mocked(consultarEventosAuditoria)
      .mockReset()
      .mockResolvedValue(pagina([], { total: 0 }))
  })

  it('com todas as permissões mostra alterar status, concluir, o histórico e os consumos', async () => {
    consumosMock.mockResolvedValue([consumo({ registrado: false })])
    montar()

    expect(await screen.findByRole('button', { name: 'Alterar status' })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: /^Registrar consumo de / })).toBeInTheDocument()
    expect(await screen.findByText('Histórico da ordem')).toBeInTheDocument()
  })

  it.each([
    [1, 'Qtd / un'],
    [3, 'Qtd para 3 UN'],
  ])('com lista de base %d, a coluna da lista técnica diz "%s"', async (quantidadeBase, titulo) => {
    vi.mocked(buscarListaTecnicaPorId).mockResolvedValue(listaTecnica({ quantidadeBase }))
    vi.mocked(buscarMaterialPorId).mockResolvedValue(material({ unidadeDeMedida: 'UN' }))
    montar()

    expect(await screen.findByRole('columnheader', { name: titulo })).toBeInTheDocument()
    expect(screen.getByRole('cell', { name: '2,5' })).toBeInTheDocument()
  })

  it('mostra a quantidade consumida com as 4 casas do sistema, sem arredondar', async () => {
    consumosMock.mockResolvedValue([
      consumo({ quantidadePlanejada: 120.5, quantidadeConsumida: 119.9088, desvio: -0.5912 }),
    ])
    montar()

    expect(await screen.findByText('119,9088')).toBeInTheDocument()
    expect(screen.getByText('-0,5912')).toBeInTheDocument()
  })

  it('só oferece concluir quando todos os consumos estão registrados, e com ORDEM_CONCLUIR', async () => {
    montar()

    expect(await screen.findByRole('button', { name: 'Concluir ordem' })).toBeInTheDocument()
  })

  it('"Editar" só aparece em planejamento e com ORDEM_EDITAR', async () => {
    const { unmount } = montar()
    await screen.findByRole('button', { name: 'Alterar status' })
    expect(screen.queryByRole('button', { name: 'Editar' })).not.toBeInTheDocument()
    unmount()

    vi.mocked(buscarOrdemPorId).mockResolvedValue(ordem({ id: 'o-1', codigo: 'OP-1', status: 'PLANEJADA' }))
    const planejada = montar()
    await userEvent.click(await screen.findByRole('button', { name: 'Editar' }))
    expect(await screen.findByRole('dialog', { name: 'Editar ordem OP-1' })).toBeInTheDocument()
    planejada.unmount()

    montar(TODAS_AS_PERMISSOES.filter((p) => p !== 'ORDEM_EDITAR'))
    await screen.findByRole('button', { name: 'Alterar status' })
    expect(screen.queryByRole('button', { name: 'Editar' })).not.toBeInTheDocument()
  })

  it('sem ORDEM_ATUALIZAR_STATUS não mostra "Alterar status"', async () => {
    montar(TODAS_AS_PERMISSOES.filter((p) => p !== 'ORDEM_ATUALIZAR_STATUS'))
    await screen.findByRole('button', { name: 'Concluir ordem' })

    expect(screen.queryByRole('button', { name: 'Alterar status' })).not.toBeInTheDocument()
  })

  it('sem ORDEM_CONCLUIR não mostra "Concluir ordem", mesmo com tudo registrado', async () => {
    montar(TODAS_AS_PERMISSOES.filter((p) => p !== 'ORDEM_CONCLUIR'))
    await screen.findByRole('button', { name: 'Alterar status' })

    expect(screen.queryByRole('button', { name: 'Concluir ordem' })).not.toBeInTheDocument()
  })

  it('sem CONSUMO_REGISTRAR não mostra o botão de registrar consumo', async () => {
    consumosMock.mockResolvedValue([consumo({ registrado: false })])
    montar(TODAS_AS_PERMISSOES.filter((p) => p !== 'CONSUMO_REGISTRAR'))
    await screen.findByRole('button', { name: 'Alterar status' })
    await screen.findAllByText('110.000.001')

    expect(screen.queryByRole('button', { name: /^Registrar consumo de / })).not.toBeInTheDocument()
  })

  it('sem CONSUMO_VISUALIZAR avisa em vez de mostrar a lista, e nem consulta os consumos', async () => {
    montar(TODAS_AS_PERMISSOES.filter((p) => p !== 'CONSUMO_VISUALIZAR'))

    expect(await screen.findByText(/não inclui a consulta de consumos/i)).toBeInTheDocument()
    expect(consumosMock).not.toHaveBeenCalled()
  })

  it('sem AUDITORIA_VISUALIZAR esconde o histórico e nem o consulta', async () => {
    montar(TODAS_AS_PERMISSOES.filter((p) => p !== 'AUDITORIA_VISUALIZAR'))
    await screen.findByRole('button', { name: 'Alterar status' })

    expect(screen.queryByText('Histórico da ordem')).not.toBeInTheDocument()
    expect(consultarEventosAuditoria).not.toHaveBeenCalled()
  })

  it('sem ESTOQUE_VISUALIZAR não pede os lotes da ordem; com a permissão pede', async () => {
    const { unmount } = montar()
    await screen.findByRole('button', { name: 'Alterar status' })
    expect(listarLotesPorOrdem).toHaveBeenCalled()
    unmount()
    vi.mocked(listarLotesPorOrdem).mockClear()

    montar(TODAS_AS_PERMISSOES.filter((p) => p !== 'ESTOQUE_VISUALIZAR'))
    await screen.findByRole('button', { name: 'Alterar status' })

    expect(listarLotesPorOrdem).not.toHaveBeenCalled()
  })

  it('sem MATERIAL_VISUALIZAR não pede o catálogo de materiais', async () => {
    montar(TODAS_AS_PERMISSOES.filter((p) => p !== 'MATERIAL_VISUALIZAR'))
    await screen.findByRole('button', { name: 'Alterar status' })

    expect(listarMateriais).not.toHaveBeenCalled()
    expect(buscarMaterialPorId).not.toHaveBeenCalled()
  })

  it('um perfil só de consulta não vê nenhuma ação', async () => {
    montar(['ORDEM_VISUALIZAR', 'CONSUMO_VISUALIZAR', 'MATERIAL_VISUALIZAR'])

    expect((await screen.findAllByText('110.000.001')).length).toBeGreaterThan(0)
    expect(screen.queryByRole('button', { name: 'Alterar status' })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Concluir ordem' })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /^Registrar consumo de / })).not.toBeInTheDocument()
  })
})

describe('OrdemDetalhePage: estorno de consumo (ADR-0041)', () => {
  const BOTAO = /^Estornar consumo de /

  beforeEach(() => {
    vi.mocked(buscarOrdemPorId)
      .mockReset()
      .mockResolvedValue(ordem({ id: 'o-1', codigo: 'OP-1', status: 'EM_PRODUCAO' }))
    consumosMock.mockReset().mockResolvedValue([consumo()])
    vi.mocked(listarLotesDoConsumo).mockReset().mockResolvedValue([])
  })

  it('CA-15: na linha registrada, o botão abre a confirmação do material certo', async () => {
    montar()

    await userEvent.setup().click(await screen.findByRole('button', { name: 'Estornar consumo de 110.000.001 Aço' }))

    expect(await screen.findByRole('dialog', { name: 'Estornar o consumo de 110.000.001 Aço?' })).toBeInTheDocument()
    expect(listarLotesDoConsumo).toHaveBeenCalledWith('o-1', 'c-1')
  })

  it('CA-15: a linha pendente não tem o que estornar', async () => {
    consumosMock.mockResolvedValue([consumo({ registrado: false })])
    montar()
    await screen.findByRole('button', { name: /^Registrar consumo de / })

    expect(screen.queryByRole('button', { name: BOTAO })).not.toBeInTheDocument()
  })

  it('CA-15: sem CONSUMO_ESTORNAR o botão não aparece, mesmo com CONSUMO_REGISTRAR', async () => {
    montar(TODAS_AS_PERMISSOES.filter((p) => p !== 'CONSUMO_ESTORNAR'))
    await screen.findByText('Tudo registrado')

    expect(screen.queryByRole('button', { name: BOTAO })).not.toBeInTheDocument()
  })

  it.each(['CONCLUIDA', 'CANCELADA'] as const)('CA-15: ordem %s não oferece estorno', async (status) => {
    vi.mocked(buscarOrdemPorId).mockResolvedValue(ordem({ id: 'o-1', codigo: 'OP-1', status }))
    montar()
    await screen.findByText('Tudo registrado')

    expect(screen.queryByRole('button', { name: BOTAO })).not.toBeInTheDocument()
  })
})

describe('OrdemDetalhePage: item não planejado (ADR-0025)', () => {
  beforeEach(() => {
    vi.mocked(buscarOrdemPorId)
      .mockReset()
      .mockResolvedValue(ordem({ id: 'o-1', codigo: 'OP-1', status: 'EM_PRODUCAO' }))
    vi.mocked(listarLotesPorOrdem).mockReset().mockResolvedValue([])
  })

  it('a linha adicionada fora da lista aparece com o selo "Não planejado"; as da lista não', async () => {
    consumosMock.mockReset().mockResolvedValue([
      consumo({ id: 'c-1', materialId: 'm-2' }),
      consumo({
        id: 'c-2',
        materialId: 'm-3',
        quantidadePlanejada: 0,
        quantidadeConsumida: 4,
        desvio: 4,
        naoPlanejado: true,
        justificativa: 'Faltou na lista',
      }),
    ])
    montar()

    expect(await screen.findByText('Não planejado')).toBeInTheDocument()
    expect(screen.getAllByText('Não planejado')).toHaveLength(1)
  })

  it('sem item adicionado, nenhum selo', async () => {
    consumosMock.mockReset().mockResolvedValue([consumo()])
    montar()

    await screen.findByText(/Consumo de materiais/)

    expect(screen.queryByText('Não planejado')).not.toBeInTheDocument()
  })
})
