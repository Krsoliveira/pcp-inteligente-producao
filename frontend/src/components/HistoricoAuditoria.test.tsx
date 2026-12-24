import { screen, within } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import { consultarEventosAuditoria } from '../api/auditoria'
import { pagina } from '../test/fabricas'
import { renderizarTela } from '../test/renderizar'
import type { AcaoAuditoria, EventoAuditoria, TipoEntidade } from '../types'
import { HistoricoAuditoria } from './HistoricoAuditoria'

vi.mock('../api/auditoria', () => ({ consultarEventosAuditoria: vi.fn() }))

function evento(
  acao: AcaoAuditoria,
  detalhes: EventoAuditoria['detalhes'],
  tipoEntidade: TipoEntidade = 'ORDEM_PRODUCAO',
): EventoAuditoria {
  return {
    id: `e-${acao}`,
    tipoEntidade,
    entidadeId: 'o-1',
    referencia: 'OP-1',
    acao,
    usuario: 'ana',
    ocorridoEm: '2026-10-01T10:00:00Z',
    detalhes,
  }
}

async function montarCom(...eventos: EventoAuditoria[]) {
  vi.mocked(consultarEventosAuditoria).mockResolvedValue(pagina(eventos, { total: eventos.length }))
  renderizarTela(<HistoricoAuditoria tipoEntidade="ORDEM_PRODUCAO" entidadeId="o-1" />)
  return screen.findAllByRole('listitem')
}

describe('HistoricoAuditoria: ordem', () => {
  it('pede os eventos do mais antigo ao mais recente, o fluxo do registro', async () => {
    await montarCom(evento('CRIADO', { codigo: 'OP-1' }))

    expect(consultarEventosAuditoria).toHaveBeenLastCalledWith(expect.objectContaining({ ordem: 'ANTIGOS_PRIMEIRO' }))
  })

  it('mostra os eventos na ordem em que o servidor os devolve, sem reordenar', async () => {
    const itens = await montarCom(
      evento('CRIADO', { codigo: 'OP-1' }),
      evento('STATUS_ALTERADO', { status: { de: 'PLANEJADA', para: 'LIBERADA' } }),
      evento('ORDEM_CONCLUIDA', { status: { de: 'EM_PRODUCAO', para: 'CONCLUIDA' } }),
    )

    expect(itens.map((i) => i.textContent)).toEqual([
      expect.stringContaining('Criado'),
      expect.stringContaining('Status alterado'),
      expect.stringContaining('Ordem concluída'),
    ])
  })

  it('aceita pedir o mais recente primeiro', async () => {
    vi.mocked(consultarEventosAuditoria).mockResolvedValue(pagina([evento('CRIADO', {})], { total: 1 }))
    renderizarTela(<HistoricoAuditoria tipoEntidade="PERFIL_ACESSO" entidadeId="p-1" ordem="RECENTES_PRIMEIRO" />)
    await screen.findAllByRole('listitem')

    expect(consultarEventosAuditoria).toHaveBeenLastCalledWith(expect.objectContaining({ ordem: 'RECENTES_PRIMEIRO' }))
  })
})

describe('HistoricoAuditoria', () => {
  it('mostra o código do material com a mesma máscara do resto do sistema', async () => {
    await montarCom(evento('CRIADO', { material: '105000003' }))

    expect(await screen.findByText('105.000.003')).toBeInTheDocument()
  })

  it('campo sem rótulo cadastrado aparece em palavras, não no nome técnico', async () => {
    await montarCom(evento('CRIADO', { consumosProjetados: 3 }))

    expect(await screen.findByText('Consumos projetados')).toBeInTheDocument()
    expect(screen.queryByText('consumosProjetados')).not.toBeInTheDocument()
  })

  it('lista técnica copiada: diz de qual versão ela partiu', async () => {
    const [item] = await montarCom(evento('CRIADO', { versaoDeOrigem: 'v2', versao: 'v3' }, 'LISTA_TECNICA'))

    expect([...item.querySelectorAll('dl > div')].map((par) => par.textContent)).toEqual([
      'Versãov3',
      'Criada a partir da versãov2',
    ])
  })

  it('lista técnica: mostra número, componentes e base com rótulos, sem o identificador interno', async () => {
    const [item] = await montarCom(
      evento(
        'CRIADO',
        {
          listaId: '0198-interno',
          numeroLista: 'LT-0007',
          componentes: 3,
          quantidadeBase: '1500.5',
        },
        'LISTA_TECNICA',
      ),
    )

    expect([...item.querySelectorAll('dl > div')].map((par) => par.textContent)).toEqual([
      'ListaLT-0007',
      'Quantidade base1.500,5',
      'Componentes3',
    ])
    expect(item).not.toHaveTextContent('0198-interno')
  })

  it('mudança de status mostra os dois status como selos, sem texto riscado', async () => {
    const [item] = await montarCom(evento('STATUS_ALTERADO', { status: { de: 'EM_PRODUCAO', para: 'CANCELADA' } }))

    expect(within(item).getByText('Em produção')).toBeInTheDocument()
    expect(within(item).getByText('Cancelada')).toBeInTheDocument()
    expect(item.querySelector('s')).toBeNull()
  })

  it('a unidade de medida vai junto das quantidades, sem uma linha própria', async () => {
    const [item] = await montarCom(
      evento('CONSUMO_REGISTRADO', {
        unidadeDeMedida: 'kg',
        quantidadePlanejada: '80',
        quantidadeConsumida: '80',
        desvio: '0',
      }),
    )

    expect(within(item).getAllByText('80 kg')).toHaveLength(2)
    expect(within(item).queryByText('Unidade')).not.toBeInTheDocument()
  })

  it('sem quantidade no evento, a unidade continua aparecendo', async () => {
    const [item] = await montarCom(evento('CRIADO', { descricao: 'Aço', unidadeDeMedida: 'kg' }, 'MATERIAL'))

    expect(within(item).getByText('Unidade')).toBeInTheDocument()
  })

  it('os lotes do consumo viram uma etiqueta por lote, com a quantidade e a unidade', async () => {
    const [item] = await montarCom(
      evento('CONSUMO_REGISTRADO', { unidadeDeMedida: 'kg', quantidadeConsumida: '100', lotes: '14: 80; 7: 20' }),
    )

    expect(within(item).getByText('Lote 14 · 80 kg')).toBeInTheDocument()
    expect(within(item).getByText('Lote 7 · 20 kg')).toBeInTheDocument()
  })

  it.each([
    ['ORDEM_CONCLUIDA', { status: { de: 'EM_PRODUCAO', para: 'CONCLUIDA' } }, 'sucesso'],
    ['STATUS_ALTERADO', { status: { de: 'EM_PRODUCAO', para: 'CANCELADA' } }, 'erro'],
    ['STATUS_ALTERADO', { status: { de: 'PLANEJADA', para: 'LIBERADA' } }, 'informacao'],
    ['CONSUMO_REGISTRADO', { quantidadeConsumida: '80', desvio: '0' }, 'informacao'],
    ['CONSUMO_REGISTRADO', { quantidadeConsumida: '85', desvio: '5' }, 'atencao'],
    ['EXCLUIDO', { codigo: 'X' }, 'erro'],
  ] as const)('o evento %s %j recebe o tom %s', async (acao, detalhes, tom) => {
    const [item] = await montarCom(evento(acao, detalhes))

    expect(item).toHaveAttribute('data-tom', tom)
  })
})

describe('HistoricoAuditoria: estorno de consumo (ADR-0041)', () => {
  it('CA-15: na ordem mostra o que foi estornado, o motivo e a justificativa anterior', async () => {
    const [item] = await montarCom(
      evento('CONSUMO_ESTORNADO', {
        material: '110000001',
        quantidadeEstornada: '80.5',
        unidadeDeMedida: 'kg',
        motivo: 'Lote trocado',
        justificativaAnterior: 'Perda no corte',
        lotes: 'L1: 80.5',
      }),
    )

    expect(item).toHaveTextContent('Consumo estornado')
    expect(item).toHaveTextContent('Estornado80,5 kg')
    expect(item).toHaveTextContent('MotivoLote trocado')
    expect(item).toHaveTextContent('Justificativa anteriorPerda no corte')
    expect(within(item).getByText('Lote L1 · 80,5 kg')).toBeInTheDocument()
  })

  it('CA-15: no lote mostra o saldo antes e depois', async () => {
    const [item] = await montarCom(
      evento(
        'LOTE_ESTORNADO',
        {
          ordemProducao: 'OP-1',
          quantidade: '80',
          unidadeDeMedida: 'kg',
          motivo: 'Lote trocado',
          saldo: { de: '0', para: '80' },
        },
        'LOTE',
      ),
    )

    expect(item).toHaveTextContent('Saldo devolvido por estorno')
    expect(item).toHaveTextContent('Saldo0 kg → 80 kg')
  })
})
