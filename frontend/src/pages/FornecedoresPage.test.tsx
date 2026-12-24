import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { consultarEventosAuditoria } from '../api/auditoria'
import {
  buscarFornecedor,
  cadastrarFornecedor,
  desativarFornecedor,
  editarFornecedor,
  pesquisarFornecedores,
  reativarFornecedor,
} from '../api/fornecedores'
import { erroDeRede, erroHttp } from '../test/erros'
import { fornecedor, pagina, TODAS_AS_PERMISSOES } from '../test/fabricas'
import { renderizarTela } from '../test/renderizar'
import type { EventoAuditoria, Permissao } from '../types'
import { FornecedoresPage } from './FornecedoresPage'

vi.mock('../api/auditoria', () => ({ consultarEventosAuditoria: vi.fn() }))
vi.mock('../api/fornecedores', async (importarOriginal) => ({
  ...(await importarOriginal<typeof import('../api/fornecedores')>()),
  pesquisarFornecedores: vi.fn(),
  buscarFornecedor: vi.fn(),
  cadastrarFornecedor: vi.fn(),
  editarFornecedor: vi.fn(),
  desativarFornecedor: vi.fn(),
  reativarFornecedor: vi.fn(),
}))

const acos = fornecedor({ versao: 3 })
const tintas = fornecedor({ id: 'f-2', nome: 'Tintas Norte', cnpj: null, ativo: false })
const sem = (...negadas: Permissao[]) => TODAS_AS_PERMISSOES.filter((p) => !negadas.includes(p))
const botao = (name: string | RegExp) => screen.getByRole('button', { name })
const clicar = async (name: string | RegExp) => userEvent.click(await screen.findByRole('button', { name }))

beforeEach(() => {
  vi.resetAllMocks()
  vi.mocked(pesquisarFornecedores).mockResolvedValue(pagina([acos, tintas]))
})

describe('FornecedoresPage: consulta (CA-12)', () => {
  it('lista os fornecedores com o CNPJ pontuado e a situação', async () => {
    renderizarTela(<FornecedoresPage />)

    expect(await screen.findByRole('row', { name: /Aços Brasil Ltda 12\.ABC\.345\/01DE-35 Ativo/ })).toBeInTheDocument()
    expect(screen.getByRole('row', { name: /Tintas Norte — Inativo/ })).toBeInTheDocument()
    expect(screen.getByText('2 fornecedores cadastrados')).toBeInTheDocument()
  })

  it('pesquisa por nome ou CNPJ e situação, volta à primeira página e guarda os filtros na URL', async () => {
    renderizarTela(<FornecedoresPage />, { rotas: ['/?pagina=0&tamanho=10'] })
    await screen.findByText('Aços Brasil Ltda')

    await userEvent.type(screen.getByLabelText('Nome ou CNPJ'), ' tint ')
    await userEvent.click(screen.getByRole('combobox', { name: 'Situação' }))
    await userEvent.click(await screen.findByRole('option', { name: 'Inativos' }))
    await clicar('Pesquisar')

    await waitFor(() =>
      expect(pesquisarFornecedores).toHaveBeenLastCalledWith({ busca: 'tint', ativo: false, pagina: 0, tamanho: 10 }),
    )
    expect(screen.getByTestId('rota')).toHaveTextContent('/?tamanho=10&busca=tint&situacao=INATIVO')
  })

  it('situação desconhecida na URL mostra todas', async () => {
    renderizarTela(<FornecedoresPage />, { rotas: ['/?situacao=toString'] })
    await screen.findByText('Aços Brasil Ltda')

    expect(pesquisarFornecedores).toHaveBeenCalledWith({ busca: undefined, ativo: undefined, pagina: 0, tamanho: 25 })
  })

  it('filtro sem resultado diz que foi o filtro e oferece limpar', async () => {
    vi.mocked(pesquisarFornecedores).mockResolvedValueOnce(pagina([]))
    renderizarTela(<FornecedoresPage />, { rotas: ['/?busca=xyz'] })

    expect(await screen.findByText('Nenhum fornecedor encontrado com os filtros')).toBeInTheDocument()
    await clicar('Limpar filtros')

    expect(await screen.findByText('Aços Brasil Ltda')).toBeInTheDocument()
    expect(screen.getByLabelText('Nome ou CNPJ')).toHaveValue('')
  })

  it('sem nenhum fornecedor, explica e oferece o cadastro só a quem pode', async () => {
    vi.mocked(pesquisarFornecedores).mockResolvedValue(pagina([]))
    const { unmount } = renderizarTela(<FornecedoresPage />)
    expect(await screen.findByRole('button', { name: 'Cadastrar primeiro fornecedor' })).toBeInTheDocument()
    unmount()

    renderizarTela(<FornecedoresPage />, { permissoes: sem('FORNECEDOR_CADASTRAR') })
    expect(await screen.findByText('Nenhum fornecedor cadastrado')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Cadastrar primeiro fornecedor' })).not.toBeInTheDocument()
  })

  it('falha ao carregar não parece lista vazia', async () => {
    vi.mocked(pesquisarFornecedores).mockRejectedValue(erroDeRede())
    renderizarTela(<FornecedoresPage />)

    expect(await screen.findByRole('alert')).toHaveTextContent(/conectar ao sistema/)
    expect(screen.queryByText(/Nenhum fornecedor|0 fornecedores/)).not.toBeInTheDocument()
  })
})

describe('FornecedoresPage: permissões (CA-10)', () => {
  it.each<[Permissao, RegExp]>([
    ['FORNECEDOR_CADASTRAR', /^Novo fornecedor/],
    ['FORNECEDOR_EDITAR', /^Editar fornecedor/],
    ['FORNECEDOR_DESATIVAR', /^(Desativar|Reativar) fornecedor/],
    ['AUDITORIA_VISUALIZAR', /^Ver histórico/],
  ])('sem %s o botão não aparece', async (permissao, nome) => {
    const { unmount } = renderizarTela(<FornecedoresPage />)
    await screen.findByText('Aços Brasil Ltda')
    expect(screen.getAllByRole('button', { name: nome }).length).toBeGreaterThan(0)
    unmount()

    renderizarTela(<FornecedoresPage />, { permissoes: sem(permissao) })
    await screen.findByText('Aços Brasil Ltda')
    expect(screen.queryAllByRole('button', { name: nome })).toHaveLength(0)
  })
})

describe('FornecedoresPage: cadastro e edição', () => {
  it('cadastra com o CNPJ sem pontuação e atualiza a lista', async () => {
    vi.mocked(cadastrarFornecedor).mockResolvedValue(acos)
    renderizarTela(<FornecedoresPage />)
    await clicar('Novo fornecedor')
    await userEvent.type(await screen.findByLabelText(/^Nome \*/), '  Metais Sul ')
    await userEvent.type(screen.getByLabelText('CNPJ'), '12.abc.345/01de-35')

    await clicar('Cadastrar')

    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
    expect(cadastrarFornecedor).toHaveBeenCalledWith({ nome: 'Metais Sul', cnpj: '12ABC34501DE35' })
    expect(pesquisarFornecedores).toHaveBeenCalledTimes(2)
  })

  it('sem nome ou com o CNPJ incompleto, avisa em cada campo e não envia; sem CNPJ, envia', async () => {
    vi.mocked(cadastrarFornecedor).mockResolvedValue(acos)
    renderizarTela(<FornecedoresPage />)
    await clicar('Novo fornecedor')
    await userEvent.type(await screen.findByLabelText('CNPJ'), '123.456.789-09')

    await clicar('Cadastrar')

    expect(screen.getByLabelText(/^Nome \*/)).toHaveAccessibleDescription('Informe o nome do fornecedor.')
    expect(screen.getByLabelText('CNPJ')).toHaveAccessibleDescription(/O CNPJ tem 14 caracteres/)
    expect(cadastrarFornecedor).not.toHaveBeenCalled()

    await userEvent.clear(screen.getByLabelText('CNPJ'))
    await userEvent.type(screen.getByLabelText(/^Nome \*/), 'Metais Sul')
    await clicar('Cadastrar')
    await waitFor(() => expect(cadastrarFornecedor).toHaveBeenCalledWith({ nome: 'Metais Sul', cnpj: null }))
  })

  it('CNPJ com dígito errado: a recusa do servidor aparece no campo e some ao digitar', async () => {
    vi.mocked(cadastrarFornecedor).mockRejectedValue(
      erroHttp(400, {
        detail: 'Um ou mais campos são inválidos.',
        erros: { cnpj: 'CNPJ inválido. Confira os 14 caracteres' },
      }),
    )
    renderizarTela(<FornecedoresPage />)
    await clicar('Novo fornecedor')
    await userEvent.type(await screen.findByLabelText(/^Nome \*/), 'Metais Sul')
    await userEvent.type(screen.getByLabelText('CNPJ'), '12ABC34501DE36')

    await clicar('Cadastrar')

    await waitFor(() => expect(screen.getByLabelText('CNPJ')).toHaveAccessibleDescription(/CNPJ inválido/))
    expect(screen.queryByText('Um ou mais campos são inválidos.')).not.toBeInTheDocument()
    await userEvent.type(screen.getByLabelText('CNPJ'), '{Backspace}5')
    expect(screen.getByLabelText('CNPJ')).toHaveAccessibleDescription(/Opcional/)
  })

  it('nome repetido mostra o motivo, mantém o digitado e não oferece recarregar', async () => {
    vi.mocked(cadastrarFornecedor).mockRejectedValue(
      erroHttp(409, { detail: 'Já existe um fornecedor com o nome "Metais Sul".' }),
    )
    renderizarTela(<FornecedoresPage />)
    await clicar('Novo fornecedor')
    await userEvent.type(await screen.findByLabelText(/^Nome \*/), 'metais sul')

    await clicar('Cadastrar')

    expect(await screen.findByText('Já existe um fornecedor com o nome "Metais Sul".')).toBeInTheDocument()
    expect(screen.getByLabelText(/^Nome \*/)).toHaveValue('metais sul')
    expect(screen.queryByRole('button', { name: 'Carregar versão atual' })).not.toBeInTheDocument()
  })

  it('renomear avisa que vale para as notas e os lotes antigos e envia a versão lida', async () => {
    vi.mocked(editarFornecedor).mockResolvedValue(acos)
    renderizarTela(<FornecedoresPage />)
    await clicar('Editar fornecedor Aços Brasil Ltda')
    const nome = await screen.findByLabelText(/^Nome \*/)
    expect(screen.getByLabelText('CNPJ')).toHaveValue('12.ABC.345/01DE-35')
    expect(screen.queryByText(/todas as notas e lotes/)).not.toBeInTheDocument()

    await userEvent.type(nome, ' ME')
    expect(screen.getByText(/todas as notas e lotes deste fornecedor/)).toBeInTheDocument()
    await clicar('Salvar')

    await waitFor(() =>
      expect(editarFornecedor).toHaveBeenCalledWith('f-1', {
        nome: 'Aços Brasil Ltda ME',
        cnpj: '12ABC34501DE35',
        versao: 3,
      }),
    )
  })

  it('salvar sem mudança fecha sem enviar', async () => {
    renderizarTela(<FornecedoresPage />)
    await clicar('Editar fornecedor Aços Brasil Ltda')

    await clicar('Salvar')

    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
    expect(editarFornecedor).not.toHaveBeenCalled()
  })

  it('outra pessoa salvou antes: bloqueia o envio até carregar a versão atual', async () => {
    vi.mocked(editarFornecedor)
      .mockRejectedValueOnce(erroHttp(409, { detail: 'Alterado por outra pessoa.', codigo: 'EDICAO_CONCORRENTE' }))
      .mockResolvedValue(acos)
    vi.mocked(buscarFornecedor).mockResolvedValue({ ...acos, nome: 'Aços do Brasil', versao: 4 })
    renderizarTela(<FornecedoresPage />)
    await clicar('Editar fornecedor Aços Brasil Ltda')
    await userEvent.clear(await screen.findByLabelText('CNPJ'))
    await clicar('Salvar')

    expect(await screen.findByText('Alterado por outra pessoa.')).toBeInTheDocument()
    expect(botao('Salvar')).toBeDisabled()
    expect(screen.getByLabelText('CNPJ')).toHaveValue('')

    await clicar('Carregar versão atual')
    await waitFor(() => expect(screen.getByLabelText(/^Nome \*/)).toHaveValue('Aços do Brasil'))
    await userEvent.clear(screen.getByLabelText('CNPJ'))
    await clicar('Salvar')

    await waitFor(() =>
      expect(editarFornecedor).toHaveBeenLastCalledWith('f-1', { nome: 'Aços do Brasil', cnpj: null, versao: 4 }),
    )
  })
})

describe('FornecedoresPage: situação e histórico', () => {
  it('desativar explica a consequência e só age depois de confirmar', async () => {
    vi.mocked(desativarFornecedor).mockResolvedValue({ ...acos, ativo: false })
    renderizarTela(<FornecedoresPage />)
    await clicar('Desativar fornecedor Aços Brasil Ltda')
    const dialogo = await screen.findByRole('dialog', { name: 'Desativar o fornecedor Aços Brasil Ltda?' })
    expect(dialogo).toHaveTextContent(/As notas e os lotes dele continuam como estão/)
    expect(desativarFornecedor).not.toHaveBeenCalled()

    await userEvent.click(within(dialogo).getByRole('button', { name: 'Desativar' }))

    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
    expect(desativarFornecedor).toHaveBeenCalledWith('f-1')
  })

  it('reativar: a recusa do servidor aparece no diálogo e a lista é relida', async () => {
    vi.mocked(reativarFornecedor).mockRejectedValue(
      erroHttp(422, { detail: 'O fornecedor "Tintas Norte" já está ativo.' }),
    )
    renderizarTela(<FornecedoresPage />)
    await clicar('Reativar fornecedor Tintas Norte')
    await clicar('Reativar')

    expect(await screen.findByText('O fornecedor "Tintas Norte" já está ativo.')).toBeInTheDocument()
    expect(reativarFornecedor).toHaveBeenCalledWith('f-2')
    await waitFor(() => expect(pesquisarFornecedores).toHaveBeenCalledTimes(2))
  })

  it('o histórico mostra a troca de nome, o CNPJ e a mudança de situação', async () => {
    const evento = {
      tipoEntidade: 'FORNECEDOR',
      entidadeId: 'f-1',
      referencia: 'Aços Brasil Ltda',
      usuario: 'ana@pcp.com',
      ocorridoEm: '2026-12-02T10:00:00Z',
    } as const
    vi.mocked(consultarEventosAuditoria).mockResolvedValue(
      pagina<EventoAuditoria>([
        {
          ...evento,
          id: 'e-1',
          acao: 'ALTERADO',
          detalhes: {
            nome: { de: 'Acos Brasil', para: 'Aços Brasil Ltda' },
            cnpj: { de: null, para: '12ABC34501DE35' },
          },
        },
        { ...evento, id: 'e-2', acao: 'STATUS_ALTERADO', detalhes: { status: { de: 'ATIVO', para: 'INATIVO' } } },
      ]),
    )
    renderizarTela(<FornecedoresPage />)
    await clicar('Ver histórico do fornecedor Aços Brasil Ltda')

    const dialogo = await screen.findByRole('dialog', { name: 'Fornecedor Aços Brasil Ltda' })
    expect(await within(dialogo).findByText('Acos Brasil')).toBeInTheDocument()
    expect(within(dialogo).getByText('12.ABC.345/01DE-35')).toBeInTheDocument()
    expect(within(dialogo).getByText('Inativo')).toBeInTheDocument()
    expect(consultarEventosAuditoria).toHaveBeenCalledWith(
      expect.objectContaining({ tipoEntidade: 'FORNECEDOR', entidadeId: 'f-1' }),
    )
  })
})
