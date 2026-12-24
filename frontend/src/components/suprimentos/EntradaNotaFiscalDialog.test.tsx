import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { AxiosError, type AxiosResponse } from 'axios'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { cadastrarFornecedor, pesquisarFornecedores } from '../../api/fornecedores'
import { listarMateriais } from '../../api/materiais'
import { registrarNotaFiscal } from '../../api/notasFiscais'
import { fornecedor, material, notaFiscal, pagina, TODAS_AS_PERMISSOES } from '../../test/fabricas'
import { renderizarTela } from '../../test/renderizar'
import type { Permissao } from '../../types'
import { EntradaNotaFiscalDialog } from './EntradaNotaFiscalDialog'

vi.mock('../../api/fornecedores', async (original) => ({
  ...(await original<typeof import('../../api/fornecedores')>()),
  pesquisarFornecedores: vi.fn(),
  cadastrarFornecedor: vi.fn(),
}))
vi.mock('../../api/materiais', () => ({ listarMateriais: vi.fn() }))
vi.mock('../../api/notasFiscais', () => ({ registrarNotaFiscal: vi.fn() }))

const ACOS = fornecedor({ id: 'f-1', nome: 'Aços Brasil Ltda', cnpj: '12ABC34501DE35' })
const METAIS = fornecedor({ id: 'f-2', nome: 'Metais Sul', cnpj: null })

const aoRegistrar = vi.fn()
const abrir = (permissoes: Permissao[] = TODAS_AS_PERMISSOES) =>
  renderizarTela(<EntradaNotaFiscalDialog aberto onFechar={vi.fn()} onRegistrada={aoRegistrar} />, { permissoes })
const campo = () => screen.getByRole('combobox', { name: /^Fornecedor/ })
const opcao = (name: string | RegExp) => screen.findByRole('option', { name })

/** Tudo menos o fornecedor. */
async function preencherONecessario() {
  await userEvent.type(screen.getByLabelText('Número da nota *'), 'NF-77')
  await userEvent.type(screen.getByLabelText('Emissão *'), '2026-09-01')
  await userEvent.type(screen.getByLabelText('Recebimento *'), '2026-09-02')
  await userEvent.click(screen.getByRole('combobox', { name: /Matéria-prima/ }))
  await userEvent.click(await opcao(/Chapa/))
  await userEvent.type(screen.getByLabelText('Lote do fornecedor *'), 'L-9')
  await userEvent.type(screen.getByLabelText('Quantidade *'), '10')
  await userEvent.type(screen.getByLabelText('Fabricação *'), '2026-08-01')
  await userEvent.type(screen.getByLabelText('Validade *'), '2031-08-01')
}

describe('EntradaNotaFiscalDialog: fornecedor', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    vi.mocked(listarMateriais).mockResolvedValue([
      material({ id: 'm-2', codigo: '110000001', descricao: 'Chapa', tipo: 'MATERIA_PRIMA' }),
    ])
    vi.mocked(pesquisarFornecedores).mockResolvedValue(pagina([ACOS, METAIS]))
    vi.mocked(registrarNotaFiscal).mockResolvedValue(notaFiscal())
  })

  it('CA-03: escolhe na lista e registra a nota com ele', async () => {
    abrir()
    await preencherONecessario()
    await userEvent.click(campo())
    await userEvent.click(await opcao(/Aços Brasil Ltda/))
    await userEvent.click(screen.getByRole('button', { name: 'Registrar nota' }))

    await waitFor(() => expect(aoRegistrar).toHaveBeenCalled())
    expect(vi.mocked(registrarNotaFiscal).mock.calls[0][0]).toMatchObject({
      fornecedor: 'Aços Brasil Ltda',
      numero: 'NF-77',
    })
  })

  it('CA-04: só pede ao servidor os ativos, e procura pelo que foi digitado', async () => {
    abrir()
    await userEvent.type(campo(), '12.abc')

    await waitFor(() =>
      expect(pesquisarFornecedores).toHaveBeenLastCalledWith({ busca: '12.abc', ativo: true, pagina: 0, tamanho: 20 }),
    )
    expect(vi.mocked(pesquisarFornecedores).mock.calls.every(([filtro]) => filtro.ativo === true)).toBe(true)
    expect(await opcao(/Aços Brasil Ltda.*12\.ABC\.345\/01DE-35/)).toBeInTheDocument()
  })

  it('texto digitado sem escolher não vale como fornecedor', async () => {
    abrir()
    await userEvent.type(campo(), 'Qualquer')
    await userEvent.click(screen.getByRole('button', { name: 'Registrar nota' }))

    expect(await screen.findByText('Escolha o fornecedor.')).toBeInTheDocument()
    expect(registrarNotaFiscal).not.toHaveBeenCalled()
  })

  it('CA-13: cadastra ali mesmo, volta com ele escolhido e mantém o que foi digitado', async () => {
    vi.mocked(pesquisarFornecedores).mockResolvedValue(pagina([]))
    vi.mocked(cadastrarFornecedor).mockResolvedValue(fornecedor({ id: 'f-9', nome: 'Nova Fundição' }))
    abrir()
    await preencherONecessario()
    await userEvent.type(campo(), 'Nova Fundição')
    await userEvent.click(await opcao('Cadastrar “Nova Fundição”'))

    const cadastro = await screen.findByRole('dialog', { name: 'Novo fornecedor' })
    expect(within(cadastro).getByLabelText('Nome *')).toHaveValue('Nova Fundição')
    await userEvent.click(within(cadastro).getByRole('button', { name: 'Cadastrar' }))

    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Novo fornecedor' })).not.toBeInTheDocument())
    expect(campo()).toHaveValue('Nova Fundição')
    expect(screen.getByLabelText('Lote do fornecedor *')).toHaveValue('L-9')
    await userEvent.click(screen.getByRole('button', { name: 'Registrar nota' }))
    await waitFor(() => expect(registrarNotaFiscal).toHaveBeenCalled())
    expect(vi.mocked(registrarNotaFiscal).mock.calls[0][0]).toMatchObject({
      fornecedor: 'Nova Fundição',
      numero: 'NF-77',
    })
  }, 15_000)

  it('quem procurou pelo CNPJ e não achou já o encontra preenchido no cadastro', async () => {
    vi.mocked(pesquisarFornecedores).mockResolvedValue(pagina([]))
    abrir()
    await userEvent.type(campo(), '12.abc.345/01de-35')
    await userEvent.click(await opcao(/^Cadastrar “12/))

    const cadastro = await screen.findByRole('dialog', { name: 'Novo fornecedor' })
    expect(within(cadastro).getByLabelText('CNPJ')).toHaveValue('12.ABC.345/01DE-35')
    expect(within(cadastro).getByLabelText('Nome *')).toHaveValue('')
  })

  it('desistir do cadastro mantém o fornecedor que já estava escolhido', async () => {
    abrir()
    await userEvent.click(campo())
    await userEvent.click(await opcao('Metais Sul'))
    await userEvent.click(campo())
    await userEvent.click(await opcao('Cadastrar novo fornecedor'))
    await userEvent.click(
      within(await screen.findByRole('dialog', { name: 'Novo fornecedor' })).getByRole('button', { name: 'Cancelar' }),
    )

    await waitFor(() => expect(campo()).toHaveValue('Metais Sul'))
  })

  it('não oferece cadastrar um nome que já está na lista', async () => {
    abrir()
    await userEvent.type(campo(), 'metais sul')

    expect(await opcao('Metais Sul')).toBeInTheDocument()
    await waitFor(() =>
      expect(pesquisarFornecedores).toHaveBeenCalledWith(expect.objectContaining({ busca: 'metais sul' })),
    )
    expect(screen.queryByRole('option', { name: /^Cadastrar/ })).not.toBeInTheDocument()
  })

  it('CA-13: sem a permissão, explica a quem pedir e não oferece o cadastro', async () => {
    vi.mocked(pesquisarFornecedores).mockResolvedValue(pagina([]))
    abrir(['NOTA_FISCAL_VISUALIZAR', 'NOTA_FISCAL_REGISTRAR', 'MATERIAL_VISUALIZAR'])
    await userEvent.type(campo(), 'Nova')

    expect(await screen.findByText('Nenhum fornecedor ativo encontrado.')).toBeInTheDocument()
    expect(screen.getByText('Não está na lista? Peça o cadastro a quem cuida dos fornecedores.')).toBeInTheDocument()
    expect(screen.queryByRole('option', { name: /^Cadastrar/ })).not.toBeInTheDocument()
  })

  it('CA-04: fornecedor desativado no meio do lançamento mostra a recusa, mantém a nota e atualiza a lista', async () => {
    vi.mocked(registrarNotaFiscal).mockRejectedValue(
      new AxiosError('422', undefined, undefined, undefined, {
        status: 422,
        data: { detail: 'O fornecedor Metais Sul está inativo.', mensagem: 'O fornecedor Metais Sul está inativo.' },
      } as AxiosResponse),
    )
    abrir()
    await preencherONecessario()
    await userEvent.click(campo())
    await userEvent.click(await opcao('Metais Sul'))
    const antes = vi.mocked(pesquisarFornecedores).mock.calls.length
    await userEvent.click(screen.getByRole('button', { name: 'Registrar nota' }))

    expect(await screen.findByText('O fornecedor Metais Sul está inativo.')).toBeInTheDocument()
    expect(screen.getByLabelText('Número da nota *')).toHaveValue('NF-77')
    await waitFor(() => expect(vi.mocked(pesquisarFornecedores).mock.calls.length).toBeGreaterThan(antes))
  })

  it('falha ao carregar os fornecedores é dita no campo', async () => {
    vi.mocked(pesquisarFornecedores).mockRejectedValue(new Error('fora do ar'))
    abrir()

    expect(await screen.findByText(/Não foi possível carregar os fornecedores\. Feche/)).toBeInTheDocument()
  })
})
