import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { alterarLayout, criarLayout, excluirLayout, listarLayouts } from '../../api/layoutsDeRelatorio'
import { erroDeRede, erroHttp } from '../../test/erros'
import { renderizarTela } from '../../test/renderizar'
import type { LayoutDeRelatorio } from '../../types'
import { ExportarPdf } from './ExportarPdf'

vi.mock('../../api/layoutsDeRelatorio')
vi.mock('../../utils/baixarArquivo', () => ({ baixarArquivo: vi.fn() }))
vi.mock('../../utils/pdf', () => ({ montarPdf: vi.fn() }))

const COLUNAS = [
  ['nome', 'Nome'],
  ['saldo', 'Saldo'],
  ['fixo', 'Fixo'],
].map(([chave, rotulo]) => ({ chave, rotulo, valor: () => 'x' }))
const SEMANAL: LayoutDeRelatorio = {
  id: 'l-1',
  relatorio: 'ESTOQUE',
  nome: 'Semanal',
  colunas: ['saldo', 'nome'],
  orientacao: 'RETRATO',
  versao: 3,
}
const CONFLITO = erroHttp(409, {
  detail: 'O layout "Semanal" foi alterado por outra pessoa.',
  codigo: 'EDICAO_CONCORRENTE',
})

const botao = (name: string) => screen.getByRole('button', { name })
const clicar = (name: string) => userEvent.click(botao(name))
const lista = () => screen.findByRole('combobox', { name: 'Layout' })
const escolher = async (nome: string) => {
  await userEvent.click(await lista())
  await userEvent.click(await screen.findByRole('option', { name: nome }))
}
const marcadas = () =>
  within(screen.getByRole('list', { name: 'Colunas do PDF' }))
    .getAllByRole<HTMLInputElement>('checkbox')
    .filter((c) => c.checked)
    .map((c) => c.closest('label')?.textContent)
const nomear = async (nome: string) => {
  const janela = await screen.findByRole('dialog', { name: /(Salvar|Renomear) layout/ })
  const campo = within(janela).getByRole('textbox')
  await userEvent.clear(campo)
  if (nome) await userEvent.type(campo, nome)
  await userEvent.click(within(janela).getByRole('button', { name: 'Salvar' }))
  return janela
}

async function abrir(layouts: LayoutDeRelatorio[] | Error = [SEMANAL]) {
  if (layouts instanceof Error) vi.mocked(listarLayouts).mockRejectedValue(layouts)
  else vi.mocked(listarLayouts).mockResolvedValue(layouts)
  renderizarTela(
    <ExportarPdf
      relatorio="ESTOQUE"
      titulo="T"
      nomeDoArquivo="t.pdf"
      colunas={COLUNAS}
      filtros={[]}
      obterLinhas={() => []}
      mensagemDeErro={() => 'Falhou.'}
      desabilitado={false}
    />,
  )
  await clicar('Exportar PDF')
}

describe('Layouts salvos na janela do PDF', () => {
  beforeEach(() => {
    vi.resetAllMocks()
  })

  it('CA-07: escolher traz as colunas, a ordem e a orientação; voltar para nenhum marca todas', async () => {
    await abrir()
    await escolher('Semanal')

    expect(listarLayouts).toHaveBeenCalledWith('ESTOQUE')
    expect(marcadas()).toEqual(['Saldo', 'Nome'])
    expect(screen.getByRole('radio', { name: 'Retrato' })).toBeChecked()
    expect(screen.queryByRole('button', { name: 'Salvar alterações' })).not.toBeInTheDocument()

    await escolher('Nenhum layout')
    expect(marcadas()).toEqual(['Nome', 'Saldo', 'Fixo'])
    expect(screen.getByRole('radio', { name: 'Paisagem' })).toBeChecked()
  })

  it('CA-14: sem layouts, explica e salva o primeiro, que fica escolhido', async () => {
    await abrir([])
    expect(await screen.findByText(/Nenhum layout salvo/)).toBeInTheDocument()
    await userEvent.click(screen.getByRole('checkbox', { name: 'Fixo' }))
    vi.mocked(criarLayout).mockResolvedValue({ ...SEMANAL, colunas: ['nome', 'saldo'], orientacao: 'PAISAGEM' })
    await clicar('Salvar layout')
    await nomear('  Semanal ')

    expect(criarLayout).toHaveBeenCalledWith('ESTOQUE', {
      nome: 'Semanal',
      colunas: ['nome', 'saldo'],
      orientacao: 'PAISAGEM',
    })
    expect(await screen.findByText('Layout "Semanal" salvo.')).toBeInTheDocument()
    expect(await lista()).toHaveTextContent('Semanal')
    expect(screen.getByRole('dialog', { name: 'Exportar PDF' })).toContainElement(document.activeElement as HTMLElement)
  })

  it('nome vazio é recusado na tela; sem colunas marcadas não dá para salvar', async () => {
    await abrir([])
    await screen.findByText(/Nenhum layout salvo/)
    await clicar('Salvar layout')
    const janela = await nomear('')
    expect(within(janela).getByText('Informe o nome do layout.')).toBeInTheDocument()
    expect(criarLayout).not.toHaveBeenCalled()

    await userEvent.click(within(janela).getByRole('button', { name: 'Cancelar' }))
    await waitFor(() => expect(janela).not.toBeInTheDocument())
    await userEvent.click(screen.getByRole('checkbox', { name: 'Todas as colunas' }))
    expect(botao('Salvar layout')).toBeDisabled()
  })

  it('CA-09: no limite, mostra a orientação do servidor sem perder o nome digitado', async () => {
    await abrir()
    await lista()
    vi.mocked(criarLayout).mockRejectedValue(
      erroHttp(422, { detail: 'Você já tem 20 layouts neste relatório, o máximo. Exclua algum para salvar outro.' }),
    )
    await clicar('Salvar layout')
    const janela = await nomear('Mais um')

    expect(await within(janela).findByRole('alert')).toHaveTextContent('Exclua algum')
    expect(within(janela).getByRole('textbox')).toHaveValue('Mais um')
  })

  it('salva as alterações do layout escolhido, com a versão lida', async () => {
    await abrir()
    await escolher('Semanal')
    await userEvent.click(screen.getByRole('checkbox', { name: 'Fixo' }))
    vi.mocked(alterarLayout).mockResolvedValue({ ...SEMANAL, colunas: ['saldo', 'nome', 'fixo'], versao: 4 })
    await clicar('Salvar alterações')

    expect(alterarLayout).toHaveBeenCalledWith('l-1', {
      nome: 'Semanal',
      colunas: ['saldo', 'nome', 'fixo'],
      orientacao: 'RETRATO',
      versao: 3,
    })
    await waitFor(() => expect(screen.queryByRole('button', { name: 'Salvar alterações' })).not.toBeInTheDocument())
  })

  it('renomear não grava as colunas mudadas na janela, que continuam pendentes', async () => {
    await abrir()
    await escolher('Semanal')
    await userEvent.click(screen.getByRole('checkbox', { name: 'Nome' }))
    vi.mocked(alterarLayout).mockResolvedValue({ ...SEMANAL, nome: 'Mensal', versao: 4 })
    await clicar('Renomear')
    await nomear('Mensal')

    expect(alterarLayout).toHaveBeenCalledWith('l-1', {
      nome: 'Mensal',
      colunas: ['saldo', 'nome'],
      orientacao: 'RETRATO',
      versao: 3,
    })
    expect(await screen.findByText('Layout "Mensal" salvo.')).toBeInTheDocument()
    expect(marcadas()).toEqual(['Saldo'])
    expect(botao('Salvar alterações')).toBeEnabled()
  })

  it('CA-13: alterado em outra aba, avisa, não deixa gravar por cima e carrega a versão atual', async () => {
    await abrir()
    await escolher('Semanal')
    await userEvent.click(screen.getByRole('checkbox', { name: 'Fixo' }))
    vi.mocked(alterarLayout).mockRejectedValue(CONFLITO)
    vi.mocked(listarLayouts).mockResolvedValue([{ ...SEMANAL, colunas: ['nome'], versao: 4 }])
    await clicar('Salvar alterações')

    expect(await screen.findByText(/alterado em outra aba ou computador/)).toBeInTheDocument()
    expect(botao('Salvar alterações')).toBeDisabled()
    await clicar('Carregar versão atual')
    await waitFor(() => expect(marcadas()).toEqual(['Nome']))
    expect(screen.queryByText(/alterado em outra aba ou computador/)).not.toBeInTheDocument()

    vi.mocked(alterarLayout).mockResolvedValue({ ...SEMANAL, versao: 5 })
    await userEvent.click(screen.getByRole('checkbox', { name: 'Fixo' }))
    await clicar('Salvar alterações')
    expect(alterarLayout).toHaveBeenLastCalledWith('l-1', expect.objectContaining({ versao: 4 }))
  })

  it('CA-15: excluir pede confirmação com o nome; cancelar não exclui; confirmar tira da lista', async () => {
    await abrir()
    await escolher('Semanal')
    await clicar('Excluir')
    let janela = await screen.findByRole('dialog', { name: 'Excluir o layout Semanal?' })
    await userEvent.click(within(janela).getByRole('button', { name: 'Cancelar' }))
    expect(excluirLayout).not.toHaveBeenCalled()
    await waitFor(() => expect(janela).not.toBeInTheDocument())

    vi.mocked(listarLayouts).mockResolvedValue([])
    await clicar('Excluir')
    janela = await screen.findByRole('dialog', { name: 'Excluir o layout Semanal?' })
    await userEvent.click(within(janela).getByRole('button', { name: 'Excluir layout' }))

    expect(excluirLayout).toHaveBeenCalledWith('l-1')
    expect(await screen.findByText(/Nenhum layout salvo/)).toBeInTheDocument()
    expect(screen.getByText('Layout "Semanal" excluído.')).toBeInTheDocument()
    expect(screen.getByRole('group', { name: 'Layouts salvos' })).toHaveFocus()
  })

  it('excluído em outra aba: avisa e deixa salvar de novo as colunas da janela', async () => {
    await abrir()
    await escolher('Semanal')
    await userEvent.click(screen.getByRole('checkbox', { name: 'Fixo' }))
    vi.mocked(alterarLayout).mockRejectedValue(erroHttp(404))
    vi.mocked(listarLayouts).mockResolvedValue([])
    await clicar('Salvar alterações')

    expect(await screen.findByText(/não existe mais/)).toBeInTheDocument()
    expect(marcadas()).toEqual(['Saldo', 'Nome', 'Fixo'])
    expect(botao('Salvar layout')).toBeEnabled()
  })

  it('CA-14: se os layouts não carregarem, avisa, deixa gerar o PDF e tentar de novo', async () => {
    await abrir(erroDeRede())

    expect(await screen.findByText(/Você ainda pode gerar o PDF/)).toBeInTheDocument()
    expect(botao('Gerar PDF')).toBeEnabled()
    vi.mocked(listarLayouts).mockResolvedValue([SEMANAL])
    await clicar('Tentar de novo')
    expect(await lista()).toBeInTheDocument()
  })
})
