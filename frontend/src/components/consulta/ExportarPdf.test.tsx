import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { renderizarTela } from '../../test/renderizar'
import { baixarArquivo } from '../../utils/baixarArquivo'
import type { ColunaDeExportacao } from '../../utils/colunasDeExportacao'
import { montarPdf } from '../../utils/pdf'
import { ExportarPdf } from './ExportarPdf'

vi.mock('../../api/layoutsDeRelatorio', () => ({ listarLayouts: vi.fn().mockResolvedValue([]) }))
vi.mock('../../utils/baixarArquivo', () => ({ baixarArquivo: vi.fn() }))
vi.mock('../../utils/pdf', () => ({ montarPdf: vi.fn() }))

type Item = { nome: string; saldo: number | null }
const COLUNAS: ColunaDeExportacao<Item>[] = [
  { chave: 'nome', rotulo: 'Nome', valor: (i) => i.nome },
  { chave: 'saldo', rotulo: 'Saldo', valor: (i) => i.saldo, numerica: true },
  { chave: 'fixo', rotulo: 'Fixo', valor: () => 'x' },
]
const ARQUIVO = new Blob(['pdf'])
const documento = () => vi.mocked(montarPdf).mock.calls[0][0]
const rotulos = () =>
  within(screen.getByRole('list', { name: 'Colunas do PDF' }))
    .getAllByRole('checkbox')
    .map((c) => c.closest('label')?.textContent)
const gerar = () => userEvent.click(screen.getByRole('button', { name: 'Gerar PDF' }))

async function abrir(
  obterLinhas: () => Item[] | Promise<Item[]> = () => [
    { nome: 'Aço', saldo: 1234.5 },
    { nome: 'Pino', saldo: null },
  ],
) {
  renderizarTela(
    <ExportarPdf
      relatorio="ESTOQUE"
      titulo="Teste"
      nomeDoArquivo="teste.pdf"
      colunas={COLUNAS}
      filtros={['Só com saldo']}
      obterLinhas={obterLinhas}
      mensagemDeErro={() => 'Falhou.'}
      desabilitado={false}
    />,
  )
  await userEvent.click(screen.getByRole('button', { name: 'Exportar PDF' }))
}

describe('ExportarPdf', () => {
  beforeEach(() => {
    vi.mocked(baixarArquivo).mockReset()
    vi.mocked(montarPdf).mockReset().mockReturnValue(ARQUIVO)
  })

  it('CA-03: na primeira vez, todas as colunas vêm marcadas, na ordem do CSV, em paisagem', async () => {
    await abrir()

    expect(rotulos()).toEqual(['Nome', 'Saldo', 'Fixo'])
    screen.getAllByRole('checkbox').forEach((c) => expect(c).toBeChecked())
    expect(screen.getByRole('radio', { name: 'Paisagem' })).toBeChecked()
  })

  it('CA-02: gera só com as colunas marcadas, na ordem escolhida, e fecha a janela', async () => {
    await abrir()
    await userEvent.click(screen.getByRole('checkbox', { name: 'Fixo' }))
    await userEvent.click(screen.getByRole('button', { name: 'Descer Nome' }))
    await userEvent.click(screen.getByRole('radio', { name: 'Retrato' }))
    await gerar()

    await waitFor(() => expect(baixarArquivo).toHaveBeenCalledWith('teste.pdf', ARQUIVO))
    expect(documento()).toMatchObject({
      titulo: 'Teste',
      filtros: ['Só com saldo'],
      orientacao: 'RETRATO',
      linhas: [
        ['1.234,5', 'Aço'],
        ['—', 'Pino'],
      ],
    })
    expect(documento().colunas.map((c) => c.rotulo)).toEqual(['Saldo', 'Nome'])
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
  })

  it('CA-02: sem nenhuma coluna marcada, explica e não deixa gerar', async () => {
    await abrir()
    await userEvent.click(screen.getByRole('checkbox', { name: 'Todas as colunas' }))

    expect(screen.getByRole('alert')).toHaveTextContent('Marque ao menos uma coluna.')
    expect(screen.getByRole('button', { name: 'Gerar PDF' })).toBeDisabled()
  })

  it('CA-14: reordena só com o teclado, sem perder o foco, inclusive na ponta', async () => {
    await abrir()
    const subir = () => screen.getByRole('button', { name: 'Subir Fixo' })
    subir().focus()
    await userEvent.keyboard('{Enter}')
    expect(rotulos()).toEqual(['Nome', 'Fixo', 'Saldo'])
    expect(subir()).toHaveFocus()

    await userEvent.keyboard('{Enter}{Enter}')
    expect(rotulos()).toEqual(['Fixo', 'Nome', 'Saldo'])
    expect(subir()).toHaveFocus()
    expect(subir()).toHaveAttribute('aria-disabled', 'true')
  })

  it('a escolha continua valendo ao abrir de novo', async () => {
    await abrir()
    await userEvent.click(screen.getByRole('checkbox', { name: 'Fixo' }))
    await userEvent.click(screen.getByRole('button', { name: 'Cancelar' }))
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
    await userEvent.click(screen.getByRole('button', { name: 'Exportar PDF' }))

    expect(screen.getByRole('checkbox', { name: 'Fixo' })).not.toBeChecked()
  })

  it('CA-06: se falhar, avisa na janela, não baixa nada e deixa tentar de novo', async () => {
    const obter = vi
      .fn<() => Promise<Item[]>>()
      .mockRejectedValueOnce(new Error('rede'))
      .mockResolvedValue([{ nome: 'Aço', saldo: 1 }])
    await abrir(obter)
    await gerar()

    expect(await screen.findByRole('alert')).toHaveTextContent('Falhou.')
    expect(baixarArquivo).not.toHaveBeenCalled()
    await gerar()
    await waitFor(() => expect(baixarArquivo).toHaveBeenCalledTimes(1))
  })

  it('enquanto gera, mostra o andamento e não aceita outro clique', async () => {
    let liberar: (itens: Item[]) => void = () => {}
    await abrir(
      () =>
        new Promise((ok) => {
          liberar = ok
        }),
    )
    await gerar()

    expect(await screen.findByRole('button', { name: 'Gerando PDF…' })).toBeDisabled()
    expect(screen.getByRole('button', { name: 'Cancelar' })).toBeDisabled()
    liberar([{ nome: 'Aço', saldo: 1 }])
    await waitFor(() => expect(baixarArquivo).toHaveBeenCalledTimes(1))
  })
})
