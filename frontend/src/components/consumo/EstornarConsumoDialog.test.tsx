import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { estornarConsumo, listarLotesDoConsumo } from '../../api/consumos'
import { erroHttp } from '../../test/erros'
import { renderizarTela } from '../../test/renderizar'
import type { ConsumoMaterial } from '../../types'
import { EstornarConsumoDialog } from './EstornarConsumoDialog'

vi.mock('../../api/consumos', () => ({ estornarConsumo: vi.fn(), listarLotesDoConsumo: vi.fn() }))

const CONSUMO: ConsumoMaterial = {
  id: 'c-1',
  ordemProducaoId: 'o-1',
  materialId: 'm-aco',
  quantidadePlanejada: 80,
  quantidadeConsumida: 80,
  desvio: 0,
  unidadeDeMedida: 'kg',
  registrado: true,
  justificado: true,
  naoPlanejado: false,
  justificativa: null,
  justificadoPor: null,
  justificadoEm: null,
  criadoEm: '',
  criadoPor: '',
  atualizadoEm: '',
  atualizadoPor: '',
}

const onFechar = vi.fn()

function montar(sobrescritas: Partial<ConsumoMaterial> = {}) {
  renderizarTela(
    <EstornarConsumoDialog
      consumo={{ ...CONSUMO, ...sobrescritas }}
      nomeDoMaterial="110.000.001 Aço"
      ordemId="o-1"
      onFechar={onFechar}
    />,
  )
  return userEvent.setup()
}

const botao = () => screen.getByRole('button', { name: 'Estornar consumo' })
const campoMotivo = () => screen.getByLabelText('Motivo do estorno *')

describe('CA-15: EstornarConsumoDialog', () => {
  beforeEach(() => {
    onFechar.mockReset()
    vi.mocked(estornarConsumo).mockReset().mockResolvedValue(undefined)
    vi.mocked(listarLotesDoConsumo)
      .mockReset()
      .mockResolvedValue([
        { loteId: 'l-1', numeroLote: 'L1', quantidade: 30, unidadeDeMedida: 'kg', status: 'CONSUMIDO' },
        { loteId: 'l-2', numeroLote: 'L2', quantidade: 50.5, unidadeDeMedida: 'kg', status: 'DISPONIVEL' },
      ])
  })

  it('mostra quanto volta a cada lote e envia o motivo sem espaços nas pontas', async () => {
    const usuario = montar()

    const tabela = await screen.findByRole('table', { name: 'Lotes que recebem o saldo' })
    expect(within(tabela).getByRole('row', { name: /L1.*30 kg/ })).toBeInTheDocument()
    expect(within(tabela).getByRole('row', { name: /L2.*50,5 kg/ })).toBeInTheDocument()
    expect(listarLotesDoConsumo).toHaveBeenCalledWith('o-1', 'c-1')

    await usuario.type(campoMotivo(), '  Lote trocado ')
    await usuario.click(botao())

    await waitFor(() => expect(onFechar).toHaveBeenCalled())
    expect(estornarConsumo).toHaveBeenCalledWith('o-1', 'c-1', 'Lote trocado')
  })

  it('sem motivo não envia e avisa no campo', async () => {
    const usuario = montar()
    await screen.findByText('L1')

    await usuario.type(campoMotivo(), '   ')
    await usuario.click(botao())

    expect(campoMotivo()).toBeInvalid()
    expect(campoMotivo()).toHaveAccessibleDescription('Informe o motivo do estorno.')
    expect(estornarConsumo).not.toHaveBeenCalled()
  })

  it('limita o motivo a 500 caracteres, como o servidor', async () => {
    montar()

    expect(campoMotivo()).toHaveAttribute('maxlength', '500')
  })

  it('na recusa mostra a mensagem do servidor, mantém o motivo e não fecha', async () => {
    vi.mocked(estornarConsumo).mockRejectedValue(erroHttp(422, { detail: 'O consumo já foi estornado.' }))
    const usuario = montar()
    await screen.findByText('L1')

    await usuario.type(campoMotivo(), 'Lote trocado')
    await usuario.click(botao())

    expect(await screen.findByText('O consumo já foi estornado.')).toBeInTheDocument()
    expect(campoMotivo()).toHaveValue('Lote trocado')
    expect(onFechar).not.toHaveBeenCalled()
  })

  it('enquanto envia, os botões ficam desabilitados e não há envio em dobro', async () => {
    vi.mocked(estornarConsumo).mockReturnValue(new Promise(() => {}))
    const usuario = montar()
    await screen.findByText('L1')

    await usuario.type(campoMotivo(), 'Lote trocado')
    await usuario.dblClick(botao())

    expect(await screen.findByRole('button', { name: 'Estornando…' })).toBeDisabled()
    expect(screen.getByRole('button', { name: 'Cancelar' })).toBeDisabled()
    expect(estornarConsumo).toHaveBeenCalledTimes(1)
  })

  it('se os lotes não carregam, não deixa estornar às cegas e permite tentar de novo', async () => {
    vi.mocked(listarLotesDoConsumo).mockRejectedValueOnce(erroHttp(500))
    const usuario = montar()

    const tentar = await screen.findByRole('button', { name: 'Tentar de novo' })
    expect(botao()).toBeDisabled()
    await usuario.click(tentar)

    expect(await screen.findByText('L1')).toBeInTheDocument()
    expect(botao()).toBeEnabled()
  })

  it('consumo zero não tem lote a devolver, mas pode ser estornado', async () => {
    vi.mocked(listarLotesDoConsumo).mockResolvedValue([])
    montar({ quantidadeConsumida: 0 })

    expect(await screen.findByText(/Nenhum lote recebe saldo/)).toBeInTheDocument()
    expect(botao()).toBeEnabled()
  })

  it('avisa que a linha da lista técnica volta a ficar pendente', async () => {
    montar()
    expect(screen.getByText(/volta a ficar pendente/)).toBeInTheDocument()
  })

  it('avisa que o item fora da lista técnica sai da ordem', async () => {
    montar({ naoPlanejado: true })
    expect(screen.getByText(/sai da ordem/)).toBeInTheDocument()
  })
})
