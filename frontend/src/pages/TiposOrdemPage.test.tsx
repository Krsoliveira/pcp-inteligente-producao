import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { atualizarTipoOrdem, buscarTipoOrdem, cadastrarTipoOrdem, listarTiposOrdem } from '../api/tiposOrdem'
import { erroHttp } from '../test/erros'
import { renderizarTela } from '../test/renderizar'
import { TiposOrdemPage } from './TiposOrdemPage'

vi.mock('../api/tiposOrdem', async (importarOriginal) => ({
  ...(await importarOriginal<typeof import('../api/tiposOrdem')>()),
  listarTiposOrdem: vi.fn(),
  atualizarTipoOrdem: vi.fn(),
  cadastrarTipoOrdem: vi.fn(),
  buscarTipoOrdem: vi.fn(),
}))

const tipo = (extras: Record<string, unknown>) => ({
  id: 't-1',
  nome: 'Produção Normal',
  descricao: 'Ordem planejada',
  cor: '#1565c0',
  sigla: 'PRD',
  siglaEditavel: true,
  conversao: false,
  criadoEm: '2026-10-01T10:00:00Z',
  atualizadoEm: '2026-10-01T10:00:00Z',
  criadoPor: 'admin',
  atualizadoPor: 'admin',
  versao: 0,
  ...extras,
})

describe('TiposOrdemPage: tipo de sistema Conversão', () => {
  beforeEach(() => {
    vi.mocked(listarTiposOrdem)
      .mockReset()
      .mockResolvedValue([
        tipo({}),
        tipo({ id: 't-conv', nome: 'Conversão', descricao: 'Acabado em semiacabado', cor: '#6a1b9a', conversao: true }),
      ] as never)
  })

  it('o tipo Conversão aparece como do sistema e não tem o botão de editar', async () => {
    renderizarTela(<TiposOrdemPage />)

    await screen.findByText('Conversão')

    expect(screen.getByText('Sistema')).toBeInTheDocument()
    expect(screen.getAllByRole('button', { name: /^Editar tipo / })).toHaveLength(1) // só o tipo comum
  })

  it('os tipos do usuário seguem editáveis e sem o selo', async () => {
    vi.mocked(listarTiposOrdem).mockResolvedValue([tipo({})] as never)
    renderizarTela(<TiposOrdemPage />)

    await screen.findByText('Produção Normal')

    expect(screen.queryByText('Sistema')).not.toBeInTheDocument()
    expect(screen.getByRole('button', { name: /^Editar tipo / })).toBeInTheDocument()
  })
})

describe('TiposOrdemPage: sigla (ADR-0042)', () => {
  beforeEach(() => {
    vi.mocked(listarTiposOrdem)
      .mockReset()
      .mockResolvedValue([tipo({})] as never)
    vi.mocked(cadastrarTipoOrdem)
      .mockReset()
      .mockResolvedValue(tipo({}) as never)
    vi.mocked(atualizarTipoOrdem)
      .mockReset()
      .mockResolvedValue(tipo({}) as never)
  })

  async function abrirNovo() {
    await userEvent.click(await screen.findByRole('button', { name: 'Novo tipo' }))
    await userEvent.type(await screen.findByLabelText(/^Nome/), 'Manutenção')
  }

  async function abrirEdicao(extras: Record<string, unknown>) {
    vi.mocked(listarTiposOrdem).mockResolvedValue([tipo(extras)] as never)
    renderizarTela(<TiposOrdemPage />)
    await userEvent.click(await screen.findByRole('button', { name: /^Editar tipo / }))
    return screen.findByLabelText(/^Sigla/)
  }

  it('a lista mostra a sigla de cada tipo, ou um traço se ainda não tem', async () => {
    vi.mocked(listarTiposOrdem).mockResolvedValue([tipo({}), tipo({ id: 't-2', nome: 'Antigo', sigla: null })] as never)
    renderizarTela(<TiposOrdemPage />)

    expect(await screen.findByRole('row', { name: /Produção Normal PRD/ })).toBeInTheDocument()
    expect(screen.getByRole('row', { name: /Antigo —/ })).toBeInTheDocument()
  })

  it.each([
    ['', /2 a 4 letras/],
    ['M', /2 a 4 letras/],
    ['OP', /reservada/],
  ])('CA-14: tipo novo com a sigla "%s" avisa e não envia', async (sigla, aviso) => {
    renderizarTela(<TiposOrdemPage />)
    await abrirNovo()
    if (sigla) await userEvent.type(screen.getByLabelText(/^Sigla/), sigla)

    await userEvent.click(screen.getByRole('button', { name: 'Criar' }))

    expect(await screen.findByRole('alert')).toHaveTextContent(aviso)
    expect(cadastrarTipoOrdem).not.toHaveBeenCalled()
  })

  it('CA-14: aceita só letras, em maiúsculas, e envia a sigla', async () => {
    renderizarTela(<TiposOrdemPage />)
    await abrirNovo()
    await userEvent.type(screen.getByLabelText(/^Sigla/), 'm-a1nxyz')
    expect(screen.getByLabelText(/^Sigla/)).toHaveValue('MANX')

    await userEvent.click(screen.getByRole('button', { name: 'Criar' }))

    await waitFor(() => expect(cadastrarTipoOrdem).toHaveBeenCalled())
    expect(vi.mocked(cadastrarTipoOrdem).mock.calls[0][0]).toMatchObject({ nome: 'Manutenção', sigla: 'MANX' })
  })

  it('CA-14: com ordens, a sigla aparece bloqueada com o motivo e não vai no pedido', async () => {
    const campo = await abrirEdicao({ siglaEditavel: false })

    expect(campo).toBeDisabled()
    expect(campo).toHaveValue('PRD')
    expect(screen.getByText(/já existem ordens com esta sigla/)).toBeInTheDocument()

    await userEvent.click(screen.getByRole('button', { name: 'Salvar' }))
    await waitFor(() => expect(atualizarTipoOrdem).toHaveBeenCalled())
    expect(vi.mocked(atualizarTipoOrdem).mock.calls[0][1]).not.toHaveProperty('sigla')
  })

  it('CA-14: tipo antigo sem sigla pode recebê-la', async () => {
    const campo = await abrirEdicao({ sigla: null })
    expect(campo).toBeEnabled()

    await userEvent.type(campo, 'ant')
    await userEvent.click(screen.getByRole('button', { name: 'Salvar' }))

    await waitFor(() => expect(atualizarTipoOrdem).toHaveBeenCalled())
    expect(vi.mocked(atualizarTipoOrdem).mock.calls[0][1]).toMatchObject({ sigla: 'ANT' })
  })

  it('tipo antigo sem sigla continua salvável sem ela', async () => {
    await abrirEdicao({ sigla: null })

    await userEvent.click(screen.getByRole('button', { name: 'Salvar' }))

    await waitFor(() => expect(atualizarTipoOrdem).toHaveBeenCalled())
    expect(vi.mocked(atualizarTipoOrdem).mock.calls[0][1]).not.toHaveProperty('sigla')
  })
})

describe('TiposOrdemPage: edição', () => {
  beforeEach(() => {
    vi.mocked(listarTiposOrdem)
      .mockReset()
      .mockResolvedValue([tipo({})] as never)
  })

  it('abre a edição com os dados do tipo escolhido', async () => {
    renderizarTela(<TiposOrdemPage />)

    await userEvent.click(await screen.findByRole('button', { name: /^Editar tipo / }))

    expect(await screen.findByLabelText(/^Nome/)).toHaveValue('Produção Normal')
    expect(screen.getByLabelText('Descrição')).toHaveValue('Ordem planejada')
  })

  it('envia a versão do tipo que abriu, para o servidor recusar a edição sobre dados antigos', async () => {
    vi.mocked(listarTiposOrdem).mockResolvedValue([tipo({ versao: 4 })] as never)
    vi.mocked(atualizarTipoOrdem)
      .mockReset()
      .mockResolvedValue(tipo({}) as never)
    renderizarTela(<TiposOrdemPage />)

    await userEvent.click(await screen.findByRole('button', { name: /^Editar tipo / }))
    await userEvent.click(screen.getByRole('button', { name: 'Salvar' }))

    await waitFor(() => expect(atualizarTipoOrdem).toHaveBeenCalled())
    expect(vi.mocked(atualizarTipoOrdem).mock.calls[0]).toEqual([
      't-1',
      expect.objectContaining({ nome: 'Produção Normal', versao: 4 }),
    ])
  })

  it('outra pessoa salvou antes: avisa, mantém o que foi digitado e carrega a versão atual quando pedido', async () => {
    vi.mocked(atualizarTipoOrdem)
      .mockReset()
      .mockRejectedValueOnce(
        erroHttp(409, {
          detail: 'O tipo de ordem "Produção Normal" foi alterado por outra pessoa enquanto você editava.',
          codigo: 'EDICAO_CONCORRENTE',
        }),
      )
    vi.mocked(buscarTipoOrdem)
      .mockReset()
      .mockResolvedValue(tipo({ descricao: 'Mudado pela Ana', versao: 1 }) as never)
    renderizarTela(<TiposOrdemPage />)
    await userEvent.click(await screen.findByRole('button', { name: /^Editar tipo / }))
    const descricao = await screen.findByLabelText('Descrição')
    await userEvent.clear(descricao)
    await userEvent.type(descricao, 'Do Bruno')

    await userEvent.click(screen.getByRole('button', { name: 'Salvar' }))

    expect(await screen.findByText(/foi alterado por outra pessoa/)).toBeInTheDocument()
    expect(screen.getByLabelText('Descrição')).toHaveValue('Do Bruno')

    await userEvent.click(screen.getByRole('button', { name: 'Carregar versão atual' }))

    await waitFor(() => expect(screen.getByLabelText('Descrição')).toHaveValue('Mudado pela Ana'))
    vi.mocked(atualizarTipoOrdem).mockResolvedValue(tipo({}) as never)
    await userEvent.click(screen.getByRole('button', { name: 'Salvar' }))
    await waitFor(() => expect(atualizarTipoOrdem).toHaveBeenCalledTimes(2))
    expect(vi.mocked(atualizarTipoOrdem).mock.calls[1][1].versao).toBe(1)
  })

  it('outro conflito (nome repetido) mostra o motivo sem oferecer carregar a versão atual', async () => {
    vi.mocked(atualizarTipoOrdem)
      .mockReset()
      .mockRejectedValue(erroHttp(409, { detail: 'Já existe um tipo com esse nome.' }))
    renderizarTela(<TiposOrdemPage />)
    await userEvent.click(await screen.findByRole('button', { name: /^Editar tipo / }))

    await userEvent.click(await screen.findByRole('button', { name: 'Salvar' }))

    expect(await screen.findByText('Já existe um tipo com esse nome.')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Carregar versão atual' })).not.toBeInTheDocument()
  })
})
