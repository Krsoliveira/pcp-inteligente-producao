import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { consultarEventosAuditoria } from '../api/auditoria'
import {
  buscarCentro,
  cadastrarCentro,
  desativarCentro,
  editarCentro,
  pesquisarCentros,
  reativarCentro,
} from '../api/centrosDeTrabalho'
import { erroDeRede, erroHttp } from '../test/erros'
import { centroDeTrabalho, pagina, TODAS_AS_PERMISSOES } from '../test/fabricas'
import { renderizarTela } from '../test/renderizar'
import type { EventoAuditoria, Permissao } from '../types'
import { CentrosDeTrabalhoPage } from './CentrosDeTrabalhoPage'

vi.mock('../api/auditoria', () => ({ consultarEventosAuditoria: vi.fn() }))
vi.mock('../api/centrosDeTrabalho', async (importarOriginal) => ({
  ...(await importarOriginal<typeof import('../api/centrosDeTrabalho')>()),
  pesquisarCentros: vi.fn(),
  buscarCentro: vi.fn(),
  cadastrarCentro: vi.fn(),
  editarCentro: vi.fn(),
  desativarCentro: vi.fn(),
  reativarCentro: vi.fn(),
}))

const montagem = centroDeTrabalho({ versao: 3 })
const pintura = centroDeTrabalho({ id: 'c-2', nome: 'Pintura', descricao: null, ativo: false })
const sem = (...negadas: Permissao[]) => TODAS_AS_PERMISSOES.filter((p) => !negadas.includes(p))
const botao = (name: string | RegExp) => screen.getByRole('button', { name })
const clicar = async (name: string | RegExp) => userEvent.click(await screen.findByRole('button', { name }))

beforeEach(() => {
  vi.resetAllMocks()
  vi.mocked(pesquisarCentros).mockResolvedValue(pagina([montagem, pintura]))
})

describe('CentrosDeTrabalhoPage: consulta (CA-13)', () => {
  it('lista os centros com a descrição e a situação', async () => {
    renderizarTela(<CentrosDeTrabalhoPage />)

    expect(await screen.findByRole('row', { name: /Montagem Bancadas 1 a 4 Ativo/ })).toBeInTheDocument()
    expect(screen.getByRole('row', { name: /Pintura — Inativo/ })).toBeInTheDocument()
    expect(screen.getByText('2 centros cadastrados')).toBeInTheDocument()
  })

  it('pesquisa por nome e situação, volta à primeira página e guarda os filtros na URL', async () => {
    renderizarTela(<CentrosDeTrabalhoPage />, { rotas: ['/?pagina=0&tamanho=10'] })
    await screen.findByText('Montagem')

    await userEvent.type(screen.getByLabelText('Nome'), ' pint ')
    await userEvent.click(screen.getByRole('combobox', { name: 'Situação' }))
    await userEvent.click(await screen.findByRole('option', { name: 'Inativos' }))
    await clicar('Pesquisar')

    await waitFor(() =>
      expect(pesquisarCentros).toHaveBeenLastCalledWith({ busca: 'pint', ativo: false, pagina: 0, tamanho: 10 }),
    )
    expect(screen.getByTestId('rota')).toHaveTextContent('/?tamanho=10&busca=pint&situacao=INATIVO')
  })

  it('situação desconhecida na URL mostra todas', async () => {
    renderizarTela(<CentrosDeTrabalhoPage />, { rotas: ['/?situacao=toString'] })
    await screen.findByText('Montagem')

    expect(pesquisarCentros).toHaveBeenCalledWith({ busca: undefined, ativo: undefined, pagina: 0, tamanho: 25 })
  })

  it('filtro sem resultado diz que foi o filtro e oferece limpar', async () => {
    vi.mocked(pesquisarCentros).mockResolvedValueOnce(pagina([]))
    renderizarTela(<CentrosDeTrabalhoPage />, { rotas: ['/?busca=xyz'] })

    expect(await screen.findByText('Nenhum centro encontrado com os filtros')).toBeInTheDocument()
    await clicar('Limpar filtros')

    expect(await screen.findByText('Montagem')).toBeInTheDocument()
    expect(screen.getByLabelText('Nome')).toHaveValue('')
  })

  it('sem nenhum centro, explica e oferece o cadastro só a quem pode', async () => {
    vi.mocked(pesquisarCentros).mockResolvedValue(pagina([]))
    const { unmount } = renderizarTela(<CentrosDeTrabalhoPage />)
    expect(await screen.findByRole('button', { name: 'Cadastrar primeiro centro' })).toBeInTheDocument()
    unmount()

    renderizarTela(<CentrosDeTrabalhoPage />, { permissoes: sem('CENTRO_CADASTRAR') })
    expect(await screen.findByText('Nenhum centro de trabalho cadastrado')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Cadastrar primeiro centro' })).not.toBeInTheDocument()
  })

  it('falha ao carregar não parece lista vazia', async () => {
    vi.mocked(pesquisarCentros).mockRejectedValue(erroDeRede())
    renderizarTela(<CentrosDeTrabalhoPage />)

    expect(await screen.findByRole('alert')).toHaveTextContent(/conectar ao sistema/)
    expect(screen.queryByText(/Nenhum centro|0 centros/)).not.toBeInTheDocument()
  })
})

describe('CentrosDeTrabalhoPage: permissões (CA-11)', () => {
  it.each<[Permissao, RegExp]>([
    ['CENTRO_CADASTRAR', /^Novo centro/],
    ['CENTRO_EDITAR', /^Editar centro/],
    ['CENTRO_DESATIVAR', /^(Desativar|Reativar) centro/],
    ['AUDITORIA_VISUALIZAR', /^Ver histórico/],
  ])('sem %s o botão não aparece', async (permissao, nome) => {
    const { unmount } = renderizarTela(<CentrosDeTrabalhoPage />)
    await screen.findByText('Montagem')
    expect(screen.getAllByRole('button', { name: nome }).length).toBeGreaterThan(0)
    unmount()

    renderizarTela(<CentrosDeTrabalhoPage />, { permissoes: sem(permissao) })
    await screen.findByText('Montagem')
    expect(screen.queryAllByRole('button', { name: nome })).toHaveLength(0)
  })
})

describe('CentrosDeTrabalhoPage: cadastro e edição', () => {
  it('cadastra com os textos sem espaços nas pontas e atualiza a lista', async () => {
    vi.mocked(cadastrarCentro).mockResolvedValue(montagem)
    renderizarTela(<CentrosDeTrabalhoPage />)
    await clicar('Novo centro')
    await userEvent.type(await screen.findByLabelText(/^Nome \*/), '  Solda 2 ')
    await userEvent.type(screen.getByLabelText('Descrição'), 'Robô')

    await clicar('Cadastrar')

    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
    expect(cadastrarCentro).toHaveBeenCalledWith({ nome: 'Solda 2', descricao: 'Robô' })
    expect(pesquisarCentros).toHaveBeenCalledTimes(2)
  })

  it('sem nome, avisa no campo e não envia', async () => {
    renderizarTela(<CentrosDeTrabalhoPage />)
    await clicar('Novo centro')
    await userEvent.type(await screen.findByLabelText(/^Nome \*/), '   ')

    await clicar('Cadastrar')

    expect(screen.getByLabelText(/^Nome \*/)).toHaveAccessibleDescription('Informe o nome do centro.')
    expect(cadastrarCentro).not.toHaveBeenCalled()
  })

  it('nome repetido mostra o motivo, mantém o digitado e não oferece recarregar', async () => {
    vi.mocked(cadastrarCentro).mockRejectedValue(
      erroHttp(409, { detail: 'Já existe o centro de trabalho "Montagem".' }),
    )
    renderizarTela(<CentrosDeTrabalhoPage />)
    await clicar('Novo centro')
    await userEvent.type(await screen.findByLabelText(/^Nome \*/), 'montagem')

    await clicar('Cadastrar')

    expect(await screen.findByText('Já existe o centro de trabalho "Montagem".')).toBeInTheDocument()
    expect(screen.getByLabelText(/^Nome \*/)).toHaveValue('montagem')
    expect(screen.queryByRole('button', { name: 'Carregar versão atual' })).not.toBeInTheDocument()
  })

  it('renomear avisa que vale para todas as ordens e envia a versão lida', async () => {
    vi.mocked(editarCentro).mockResolvedValue(montagem)
    renderizarTela(<CentrosDeTrabalhoPage />)
    await clicar('Editar centro Montagem')
    const nome = await screen.findByLabelText(/^Nome \*/)
    expect(screen.queryByText(/todas as ordens deste centro/)).not.toBeInTheDocument()

    await userEvent.type(nome, ' final')
    expect(screen.getByText(/todas as ordens deste centro/)).toBeInTheDocument()
    await clicar('Salvar')

    await waitFor(() =>
      expect(editarCentro).toHaveBeenCalledWith('c-1', {
        nome: 'Montagem final',
        descricao: 'Bancadas 1 a 4',
        versao: 3,
      }),
    )
  })

  it('salvar sem mudança fecha sem enviar', async () => {
    renderizarTela(<CentrosDeTrabalhoPage />)
    await clicar('Editar centro Montagem')

    await clicar('Salvar')

    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
    expect(editarCentro).not.toHaveBeenCalled()
  })

  it('outra pessoa salvou antes: bloqueia o envio até carregar a versão atual', async () => {
    vi.mocked(editarCentro)
      .mockRejectedValueOnce(erroHttp(409, { detail: 'Alterado por outra pessoa.', codigo: 'EDICAO_CONCORRENTE' }))
      .mockResolvedValue(montagem)
    vi.mocked(buscarCentro).mockResolvedValue({ ...montagem, descricao: 'Mudado pela Ana', versao: 4 })
    renderizarTela(<CentrosDeTrabalhoPage />)
    await clicar('Editar centro Montagem')
    await userEvent.type(await screen.findByLabelText('Descrição'), ' e 5')
    await clicar('Salvar')

    expect(await screen.findByText('Alterado por outra pessoa.')).toBeInTheDocument()
    expect(botao('Salvar')).toBeDisabled()
    expect(screen.getByLabelText('Descrição')).toHaveValue('Bancadas 1 a 4 e 5')

    await clicar('Carregar versão atual')
    await waitFor(() => expect(screen.getByLabelText('Descrição')).toHaveValue('Mudado pela Ana'))
    await userEvent.type(screen.getByLabelText('Descrição'), '!')
    await clicar('Salvar')

    await waitFor(() =>
      expect(editarCentro).toHaveBeenLastCalledWith('c-1', {
        nome: 'Montagem',
        descricao: 'Mudado pela Ana!',
        versao: 4,
      }),
    )
  })
})

describe('CentrosDeTrabalhoPage: situação e histórico', () => {
  it('desativar explica a consequência e só age depois de confirmar', async () => {
    vi.mocked(desativarCentro).mockResolvedValue({ ...montagem, ativo: false })
    renderizarTela(<CentrosDeTrabalhoPage />)
    await clicar('Desativar centro Montagem')
    const dialogo = await screen.findByRole('dialog', { name: 'Desativar o centro Montagem?' })
    expect(dialogo).toHaveTextContent(/As ordens que já o usam continuam como estão/)
    expect(desativarCentro).not.toHaveBeenCalled()

    await userEvent.click(within(dialogo).getByRole('button', { name: 'Desativar' }))

    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
    expect(desativarCentro).toHaveBeenCalledWith('c-1')
  })

  it('reativar: a recusa do servidor aparece no diálogo e a lista é relida', async () => {
    vi.mocked(reativarCentro).mockRejectedValue(
      erroHttp(422, { detail: 'O centro de trabalho "Pintura" já está ativo.' }),
    )
    renderizarTela(<CentrosDeTrabalhoPage />)
    await clicar('Reativar centro Pintura')
    await clicar('Reativar')

    expect(await screen.findByText('O centro de trabalho "Pintura" já está ativo.')).toBeInTheDocument()
    expect(reativarCentro).toHaveBeenCalledWith('c-2')
    await waitFor(() => expect(pesquisarCentros).toHaveBeenCalledTimes(2))
  })

  it('o histórico mostra a troca de nome e a mudança de situação', async () => {
    const evento = {
      tipoEntidade: 'CENTRO_DE_TRABALHO',
      entidadeId: 'c-1',
      referencia: 'Montagem',
      usuario: 'ana@pcp.com',
      ocorridoEm: '2026-12-02T10:00:00Z',
    } as const
    vi.mocked(consultarEventosAuditoria).mockResolvedValue(
      pagina<EventoAuditoria>([
        { ...evento, id: 'e-1', acao: 'ALTERADO', detalhes: { nome: { de: 'Montagem A', para: 'Montagem' } } },
        { ...evento, id: 'e-2', acao: 'STATUS_ALTERADO', detalhes: { status: { de: 'ATIVO', para: 'INATIVO' } } },
      ]),
    )
    renderizarTela(<CentrosDeTrabalhoPage />)
    await clicar('Ver histórico do centro Montagem')

    const dialogo = await screen.findByRole('dialog', { name: 'Centro Montagem' })
    expect(await within(dialogo).findByText('Montagem A')).toBeInTheDocument()
    expect(within(dialogo).getByText('Inativo')).toBeInTheDocument()
    expect(consultarEventosAuditoria).toHaveBeenCalledWith(
      expect.objectContaining({ tipoEntidade: 'CENTRO_DE_TRABALHO', entidadeId: 'c-1' }),
    )
  })
})
