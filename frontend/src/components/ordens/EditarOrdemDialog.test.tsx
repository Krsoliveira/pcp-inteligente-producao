import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { pesquisarCentros } from '../../api/centrosDeTrabalho'
import { listarListasTecnicas } from '../../api/listasTecnicas'
import { buscarOrdemPorId, editarOrdem } from '../../api/ordens'
import { erroHttp } from '../../test/erros'
import { centroDeTrabalho, listaTecnica, ordem, pagina } from '../../test/fabricas'
import { renderizarTela } from '../../test/renderizar'
import type { OrdemProducao } from '../../types'
import { EditarOrdemDialog } from './EditarOrdemDialog'

vi.mock('../../api/ordens', () => ({ editarOrdem: vi.fn(), buscarOrdemPorId: vi.fn() }))
vi.mock('../../api/centrosDeTrabalho', () => ({ pesquisarCentros: vi.fn() }))
vi.mock('../../api/listasTecnicas', () => ({ listarListasTecnicas: vi.fn() }))

const editarMock = vi.mocked(editarOrdem)
const onFechar = vi.fn()

function montar(sobrescritas: Partial<OrdemProducao> = {}) {
  return renderizarTela(
    <EditarOrdemDialog
      ordem={ordem({ versao: 3, ...sobrescritas })}
      versaoDaListaAtual="v1"
      unidadeDeMedida="un"
      onFechar={onFechar}
    />,
  )
}

const campoQuantidade = () => screen.getByLabelText(/^Quantidade/)
const salvar = () => userEvent.click(screen.getByRole('button', { name: 'Salvar' }))

async function trocarQuantidade(valor: string) {
  await userEvent.clear(campoQuantidade())
  await userEvent.type(campoQuantidade(), valor)
}

async function opcoesDeLista() {
  await userEvent.click(screen.getByRole('combobox', { name: /^Versão da lista/ }))
  return (await screen.findAllByRole('option')).map((o) => o.textContent)
}

describe('EditarOrdemDialog', () => {
  beforeEach(() => {
    onFechar.mockReset()
    editarMock.mockReset().mockResolvedValue(ordem())
    vi.mocked(buscarOrdemPorId).mockReset()
    vi.mocked(pesquisarCentros)
      .mockReset()
      .mockResolvedValue(pagina([centroDeTrabalho(), centroDeTrabalho({ id: 'c-2', nome: 'Usinagem CNC' })]))
    vi.mocked(listarListasTecnicas)
      .mockReset()
      .mockResolvedValue([
        listaTecnica({ id: 'l-1', versao: 'v1', status: 'OBSOLETA' }),
        listaTecnica({ id: 'l-2', versao: 'v2', status: 'ATIVA' }),
        listaTecnica({ id: 'l-3', versao: 'v3', status: 'EM_REVISAO' }),
      ])
  })

  it('envia os campos com a versão que leu e fecha', async () => {
    montar()
    await trocarQuantidade('025')
    await salvar()

    await waitFor(() => expect(onFechar).toHaveBeenCalled())
    expect(editarMock).toHaveBeenCalledWith('o-1', {
      listaTecnicaId: 'l-1',
      centroDeTrabalho: 'Usinagem CNC',
      quantidade: 25,
      inicioPlanejado: '2026-10-01',
      fimPlanejado: '2026-10-10',
      versao: 3,
    })
  })

  it('sem nenhuma mudança, salvar só fecha', async () => {
    montar()
    await salvar()

    expect(onFechar).toHaveBeenCalled()
    expect(editarMock).not.toHaveBeenCalled()
  })

  it('avisa que o consumo será recalculado só quando a quantidade ou a lista muda', async () => {
    montar()
    expect(screen.queryByText(/consumo planejado da ordem é recalculado/)).not.toBeInTheDocument()

    await trocarQuantidade('25')

    expect(screen.getByText(/consumo planejado da ordem é recalculado/)).toBeInTheDocument()
  })

  it('mostra o consumo previsto com a versão e a quantidade novas, só depois de mudar', async () => {
    const itens = [{ id: 'i-9', materialComponenteId: 'm-2', quantidadePlanejada: 3, unidadeDeMedida: 'kg' }]
    vi.mocked(listarListasTecnicas).mockResolvedValue([
      listaTecnica({ status: 'ATIVA' }),
      listaTecnica({ id: 'l-2', versao: 'v2', status: 'ATIVA', itens }),
    ])
    montar()
    await userEvent.click(screen.getByRole('combobox', { name: /^Versão da lista/ }))
    expect(screen.queryByRole('table')).not.toBeInTheDocument()

    await userEvent.click(await screen.findByRole('option', { name: 'v2' }))
    expect(screen.getByRole('table', { name: 'Consumo previsto' })).toHaveTextContent('30 kg')
    await trocarQuantidade('5')

    expect(screen.getByRole('table', { name: 'Consumo previsto' })).toHaveTextContent('15 kg')
  })

  it('oferece a lista atual, mesmo fora de uso, e as outras versões ativas', async () => {
    montar()
    await waitFor(() =>
      expect(screen.getByRole('combobox', { name: /^Versão da lista/ })).toHaveTextContent('v1 (fora de uso)'),
    )

    expect(await opcoesDeLista()).toEqual(['v1 (fora de uso)', 'v2'])
  })

  it('se as versões não carregam, diz e mantém a atual', async () => {
    vi.mocked(listarListasTecnicas).mockRejectedValue(erroHttp(500))
    montar()

    expect(await screen.findByText(/outras versões/)).toBeInTheDocument()
    expect(screen.getByRole('combobox', { name: /^Versão da lista/ })).toHaveTextContent('v1')
  })

  it('CA-04, CA-14: oferece os centros ativos e mantém o da ordem, mesmo inativo', async () => {
    montar({ centroDeTrabalho: 'Corte a laser' })
    const campo = screen.getByRole('combobox', { name: /^Centro de trabalho/ })
    await waitFor(() => expect(campo).toHaveTextContent('Corte a laser (inativo)'))

    await userEvent.click(campo)
    expect(screen.getAllByRole('option').map((o) => o.textContent)).toEqual([
      'Corte a laser (inativo)',
      'Montagem',
      'Usinagem CNC',
    ])
    await userEvent.click(screen.getByRole('option', { name: 'Montagem' }))
    await userEvent.click(campo)
    expect(screen.getByRole('option', { name: 'Corte a laser (inativo)' })).toBeInTheDocument()
  })

  it('CA-04: com o centro inativo, mudar só a quantidade envia o mesmo centro', async () => {
    montar({ centroDeTrabalho: 'Corte a laser' })
    await trocarQuantidade('25')
    await salvar()

    await waitFor(() =>
      expect(editarMock).toHaveBeenCalledWith(
        'o-1',
        expect.objectContaining({ centroDeTrabalho: 'Corte a laser', quantidade: 25 }),
      ),
    )
  })

  it('se os centros não carregam, diz e mantém o da ordem, sem chamá-lo de inativo', async () => {
    vi.mocked(pesquisarCentros).mockRejectedValue(erroHttp(500))
    montar()

    expect(await screen.findByText(/Não foi possível carregar os centros/)).toBeInTheDocument()
    expect(screen.getByRole('combobox', { name: /^Centro de trabalho/ })).toHaveTextContent(/^Usinagem CNC$/)
  })

  it('não envia quantidade vazia nem fim antes do início', async () => {
    montar({ inicioPlanejado: '2026-10-11' })
    await trocarQuantidade('25')
    await salvar()
    expect(screen.getByText('O fim planejado não pode ser antes do início.')).toBeInTheDocument()

    await userEvent.clear(campoQuantidade())
    await salvar()
    expect(screen.getByText(/Informe a quantidade/)).toBeInTheDocument()
    expect(editarMock).not.toHaveBeenCalled()
  })

  it('outra pessoa salvou antes: mantém o digitado e só salva depois de carregar a versão atual', async () => {
    editarMock.mockRejectedValueOnce(
      erroHttp(409, { detail: 'O planejamento da ordem foi alterado por outra pessoa.', codigo: 'EDICAO_CONCORRENTE' }),
    )
    vi.mocked(buscarOrdemPorId).mockResolvedValue(ordem({ quantidade: 70, versao: 4 }))
    montar()
    await trocarQuantidade('25')
    await salvar()

    expect(await screen.findByText(/alterado por outra pessoa/)).toBeInTheDocument()
    expect(campoQuantidade()).toHaveValue('25')
    expect(screen.getByRole('button', { name: 'Salvar' })).toBeDisabled()

    await userEvent.click(screen.getByRole('button', { name: 'Carregar versão atual' }))
    await waitFor(() => expect(campoQuantidade()).toHaveValue('70'))
    await trocarQuantidade('25')
    await salvar()

    await waitFor(() => expect(editarMock).toHaveBeenCalledTimes(2))
    expect(editarMock.mock.calls[1][1].versao).toBe(4)
  })

  it('ordem liberada enquanto editava: mostra o motivo, sem oferecer recarregar', async () => {
    editarMock.mockRejectedValue(erroHttp(422, { detail: 'Só é possível editar uma ordem em planejamento.' }))
    montar()
    await trocarQuantidade('25')
    await salvar()

    expect(await screen.findByText('Só é possível editar uma ordem em planejamento.')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Carregar versão atual' })).not.toBeInTheDocument()
    expect(onFechar).not.toHaveBeenCalled()
  })
})
