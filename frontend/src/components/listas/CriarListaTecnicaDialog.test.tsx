import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { cadastrarListaTecnica, listarListasTecnicas } from '../../api/listasTecnicas'
import { listarMateriais, listarUnidades } from '../../api/materiais'
import { erroHttp } from '../../test/erros'
import { listaTecnica, material } from '../../test/fabricas'
import { renderizarTela } from '../../test/renderizar'
import { CriarListaTecnicaDialog } from './CriarListaTecnicaDialog'

vi.mock('../../api/listasTecnicas', () => ({ cadastrarListaTecnica: vi.fn(), listarListasTecnicas: vi.fn() }))
vi.mock('../../api/materiais', () => ({ listarMateriais: vi.fn(), listarUnidades: vi.fn() }))

const cadastrarMock = vi.mocked(cadastrarListaTecnica)

const modelo = listaTecnica({
  id: 'l-2',
  versao: 'v2',
  status: 'ATIVA',
  itens: [
    { id: 'i-1', materialComponenteId: 'm-2', quantidadePlanejada: 2.5, unidadeDeMedida: 'kg' },
    { id: 'i-2', materialComponenteId: 'm-3', quantidadePlanejada: 8, unidadeDeMedida: 'un' },
  ],
})

function montar(props: Partial<React.ComponentProps<typeof CriarListaTecnicaDialog>> = {}) {
  const onFechar = vi.fn()
  const onCriada = vi.fn()
  renderizarTela(<CriarListaTecnicaDialog aberto onFechar={onFechar} onCriada={onCriada} {...props} />)
  return { onFechar, onCriada }
}

describe('CriarListaTecnicaDialog', () => {
  beforeEach(() => {
    cadastrarMock.mockReset()
    vi.mocked(listarListasTecnicas).mockResolvedValue([])
    vi.mocked(listarUnidades).mockResolvedValue(['G', 'KG', 'UN'])
    vi.mocked(listarMateriais).mockResolvedValue([
      material({ id: 'm-1', codigo: '103000001', descricao: 'Viga metálica' }),
      material({ id: 'm-2', codigo: '110000001', descricao: 'Aço inox', tipo: 'MATERIA_PRIMA', unidadeDeMedida: 'kg' }),
      material({ id: 'm-3', codigo: '110000002', descricao: 'Parafuso', tipo: 'MATERIA_PRIMA', unidadeDeMedida: 'un' }),
    ])
  })

  describe('do zero', () => {
    it('começa vazio, com o material livre para escolher', async () => {
      montar()

      expect(await screen.findByText('Nova lista técnica (BOM)')).toBeInTheDocument()
      expect(screen.getByLabelText(/^Versão/)).toHaveValue('')
      expect(screen.getAllByRole('combobox', { name: /Material componente/ })).toHaveLength(1)
      expect(screen.getByRole('combobox', { name: /^Material \*/ })).not.toHaveAttribute('aria-disabled', 'true')
    })

    it('exige material, versão e ao menos um componente', async () => {
      montar()

      await userEvent.click(await screen.findByRole('button', { name: 'Criar lista' }))

      expect(await screen.findByText('Material e versão são obrigatórios.')).toBeInTheDocument()
      expect(cadastrarMock).not.toHaveBeenCalled()
    })
  })

  describe('a partir de uma versão', () => {
    it('copia os componentes, fixa o material e sugere a próxima versão', async () => {
      montar({ modelo, versoesExistentes: ['v1', 'v2'] })

      expect(await screen.findByText('Nova versão a partir da v2')).toBeInTheDocument()
      expect(screen.getByLabelText(/^Versão/)).toHaveValue('v3')
      expect(screen.getAllByRole('combobox', { name: /Material componente/ })).toHaveLength(2)
      expect(screen.getAllByLabelText('Qtd').map((c) => (c as HTMLInputElement).value)).toEqual(['2.5', '8'])
      expect(screen.getAllByLabelText('Un.').map((c) => (c as HTMLInputElement).value)).toEqual(['kg', 'un'])
      await waitFor(() =>
        expect(screen.getByRole('combobox', { name: /^Material \*/ })).toHaveAttribute('aria-disabled', 'true'),
      )
      expect(screen.getByText(/nasce em revisão/i)).toBeInTheDocument()
    })

    it('sem rótulo no padrão "v1, v2…" deixa a versão em branco para o usuário digitar', async () => {
      montar({ modelo, versoesExistentes: ['rev-a'] })

      await screen.findByText('Nova versão a partir da v2')

      expect(screen.getByLabelText(/^Versão/)).toHaveValue('')
    })

    it('envia o material do modelo, a versão digitada e os componentes ajustados', async () => {
      cadastrarMock.mockResolvedValue()
      const { onCriada, onFechar } = montar({ modelo, versoesExistentes: ['v1', 'v2'] })
      await screen.findByText('Nova versão a partir da v2')

      const qtds = screen.getAllByLabelText('Qtd')
      await userEvent.clear(qtds[0])
      await userEvent.type(qtds[0], '3')
      await userEvent.click(screen.getByRole('button', { name: 'Criar versão' }))

      await waitFor(() => expect(cadastrarMock).toHaveBeenCalled())
      expect(cadastrarMock.mock.calls[0][0]).toEqual({
        materialId: 'm-1',
        versao: 'v3',
        quantidadeBase: 1,
        itens: [
          { materialComponenteId: 'm-2', quantidadePlanejada: 3, unidadeDeMedida: 'kg' },
          { materialComponenteId: 'm-3', quantidadePlanejada: 8, unidadeDeMedida: 'un' },
        ],
        versaoDeOrigemId: 'l-2',
      })
      await waitFor(() => expect(onCriada).toHaveBeenCalledWith('m-1', 'v3'))
      expect(onFechar).toHaveBeenCalled()
    })

    it('remover um componente da cópia não altera a versão original', async () => {
      cadastrarMock.mockResolvedValue()
      montar({ modelo, versoesExistentes: ['v1', 'v2'] })
      await screen.findByText('Nova versão a partir da v2')

      await userEvent.click(screen.getByRole('button', { name: 'Remover componente 2' }))
      await userEvent.click(screen.getByRole('button', { name: 'Criar versão' }))

      await waitFor(() => expect(cadastrarMock).toHaveBeenCalled())
      expect(cadastrarMock.mock.calls[0][0].itens).toHaveLength(1)
      expect(modelo.itens).toHaveLength(2)
    })

    it('mostra o motivo quando o sistema recusa (versão repetida) e não fecha', async () => {
      cadastrarMock.mockRejectedValue(erroHttp(409, { detail: 'A versão v3 já existe para este material.' }))
      const { onFechar, onCriada } = montar({ modelo, versoesExistentes: ['v1', 'v2'] })
      await screen.findByText('Nova versão a partir da v2')

      await userEvent.click(screen.getByRole('button', { name: 'Criar versão' }))

      expect(await screen.findByText('A versão v3 já existe para este material.')).toBeInTheDocument()
      expect(onFechar).not.toHaveBeenCalled()
      expect(onCriada).not.toHaveBeenCalled()
    })
  })
})

describe('CriarListaTecnicaDialog: produto acabado como componente (ADR-0024)', () => {
  beforeEach(() => {
    cadastrarMock.mockReset()
    vi.mocked(listarMateriais).mockResolvedValue([
      material({ id: 'm-1', codigo: '103000001', descricao: 'Viga pronta', tipo: 'PRODUTO_ACABADO' }),
      material({ id: 'm-5', codigo: '103000009', descricao: 'Peça pronta Z', tipo: 'PRODUTO_ACABADO' }),
      material({ id: 'm-4', codigo: '105000001', descricao: 'Viga cortada', tipo: 'SEMIACABADO' }),
      material({ id: 'm-2', codigo: '110000001', descricao: 'Aço inox', tipo: 'MATERIA_PRIMA', unidadeDeMedida: 'kg' }),
    ])
  })

  async function escolherDono(descricao: RegExp) {
    await userEvent.click(await screen.findByRole('combobox', { name: /^Material \*/ }))
    await userEvent.click(await screen.findByRole('option', { name: descricao }))
  }

  async function componentesOferecidos() {
    await userEvent.click(screen.getAllByRole('combobox', { name: /Material componente/ })[0])
    const opcoes = screen.getAllByRole('option').map((o) => o.textContent ?? '')
    await userEvent.keyboard('{Escape}')
    return opcoes
  }

  it('lista de produto acabado oferece matéria-prima e semiacabado, e não produto acabado', async () => {
    montar()
    await escolherDono(/Viga pronta/)

    const opcoes = (await componentesOferecidos()).join(' | ')

    expect(opcoes).toContain('Aço inox')
    expect(opcoes).toContain('Viga cortada')
    expect(opcoes).not.toContain('Peça pronta Z')
    expect(screen.getByText(/Produto acabado só entra em lista de semiacabado/)).toBeInTheDocument()
  })

  it('lista de semiacabado também oferece produto acabado (a conversão) e avisa do tipo de ordem', async () => {
    montar()
    await escolherDono(/Viga cortada/)

    const opcoes = (await componentesOferecidos()).join(' | ')

    expect(opcoes).toContain('Peça pronta Z')
    expect(screen.getByText(/a ordem precisará ser do tipo Conversão/)).toBeInTheDocument()
  })

  it('sem material escolhido ainda não oferece produto acabado como componente', async () => {
    montar()

    const opcoes = (await componentesOferecidos()).join(' | ')

    expect(opcoes).not.toContain('Peça pronta Z')
  })

  it('trocar o material para um que não é semiacabado tira o produto acabado já escolhido como componente', async () => {
    montar()
    await escolherDono(/Viga cortada/)
    await userEvent.click(screen.getAllByRole('combobox', { name: /Material componente/ })[0])
    await userEvent.click(await screen.findByRole('option', { name: /Peça pronta Z/ }))
    expect(screen.getAllByRole('combobox', { name: /Material componente/ })[0]).toHaveTextContent('Peça pronta Z')

    await escolherDono(/Viga pronta/)

    await waitFor(() =>
      expect(screen.getAllByRole('combobox', { name: /Material componente/ })[0]).not.toHaveTextContent(
        'Peça pronta Z',
      ),
    )
  })
})

describe('CriarListaTecnicaDialog: quantidade base (ADR-0027)', () => {
  beforeEach(() => {
    cadastrarMock.mockReset()
    vi.mocked(listarMateriais).mockResolvedValue([
      material({ id: 'm-1', codigo: '103000001', descricao: 'Viga metálica', unidadeDeMedida: 'un' }),
      material({
        id: 'm-6',
        codigo: '105000002',
        descricao: 'Tinta preparada',
        tipo: 'SEMIACABADO',
        unidadeDeMedida: 'kg',
      }),
      material({ id: 'm-2', codigo: '110000001', descricao: 'Aço inox', tipo: 'MATERIA_PRIMA', unidadeDeMedida: 'kg' }),
    ])
  })

  async function preencherEEnviar(base: string | null) {
    await userEvent.click(await screen.findByRole('combobox', { name: /^Material \*/ }))
    await userEvent.click(await screen.findByRole('option', { name: /Tinta preparada/ }))
    await userEvent.type(screen.getByLabelText(/^Versão/), 'v1')
    if (base !== null) {
      await userEvent.clear(screen.getByLabelText(/^Quantidade base/))
      await userEvent.type(screen.getByLabelText(/^Quantidade base/), base)
    }
    await userEvent.click(screen.getAllByRole('combobox', { name: /Material componente/ })[0])
    await userEvent.click(await screen.findByRole('option', { name: /Aço inox/ }))
    await userEvent.type(screen.getByLabelText('Qtd'), '200')
    await userEvent.click(screen.getByRole('button', { name: 'Criar lista' }))
  }

  it('a base começa em 1 e a ajuda diz para quantas unidades do material os componentes valem', async () => {
    montar()
    await screen.findByText('Nova lista técnica (BOM)')

    expect(screen.getByLabelText(/^Quantidade base/)).toHaveValue('1')
    expect(screen.getByText('Os componentes valem para produzir 1 un.')).toBeInTheDocument()

    await userEvent.click(screen.getByRole('combobox', { name: /^Material \*/ }))
    await userEvent.click(await screen.findByRole('option', { name: /Tinta preparada/ }))

    expect(screen.getByText('Os componentes valem para produzir 1 kg.')).toBeInTheDocument() // a unidade é a do material produzido
  })

  it('envia a base informada (aceita vírgula)', async () => {
    cadastrarMock.mockResolvedValue()
    montar()

    await preencherEEnviar('100,5')

    await waitFor(() => expect(cadastrarMock).toHaveBeenCalled())
    expect(cadastrarMock.mock.calls[0][0]).toMatchObject({
      materialId: 'm-6',
      quantidadeBase: 100.5,
      versaoDeOrigemId: undefined,
    })
  })

  it.each(['0', '-3', 'abc', '1,00001', '123456789'])('base inválida (%s) não é enviada', async (invalida) => {
    montar()

    await preencherEEnviar(invalida)

    expect(await screen.findByRole('alert')).toHaveTextContent(/quantidade base/i)
    expect(cadastrarMock).not.toHaveBeenCalled()
  })

  it('uma nova versão copiada traz a base da versão de origem', async () => {
    const modeloComBase = listaTecnica({
      id: 'l-9',
      versao: 'v1',
      quantidadeBase: 100,
      materialId: 'm-1',
      itens: [{ id: 'i-1', materialComponenteId: 'm-2', quantidadePlanejada: 200, unidadeDeMedida: 'kg' }],
    })
    cadastrarMock.mockResolvedValue()
    montar({ modelo: modeloComBase, versoesExistentes: ['v1'] })
    await screen.findByText('Nova versão a partir da v1')

    expect(screen.getByLabelText(/^Quantidade base/)).toHaveValue('100')
    await userEvent.click(screen.getByRole('button', { name: 'Criar versão' }))

    await waitFor(() => expect(cadastrarMock).toHaveBeenCalled())
    expect(cadastrarMock.mock.calls[0][0]).toMatchObject({ quantidadeBase: 100, versao: 'v2' })
  })
})

/** O último da lista: a linha de componente recém-adicionada. */
const ultimo = <T,>(lista: T[]): T => lista[lista.length - 1]

describe('CriarListaTecnicaDialog: aviso da soma dos componentes (ADR-0037)', () => {
  beforeEach(() => {
    cadastrarMock.mockReset()
    vi.mocked(listarListasTecnicas).mockResolvedValue([])
    vi.mocked(listarUnidades).mockResolvedValue(['G', 'KG', 'UN'])
    vi.mocked(listarMateriais).mockResolvedValue([
      material({ id: 'm-bolo', codigo: '103000001', descricao: 'Bolo', unidadeDeMedida: 'KG' }),
      material({
        id: 'm-farinha',
        codigo: '110000001',
        descricao: 'Farinha',
        tipo: 'MATERIA_PRIMA',
        unidadeDeMedida: 'KG',
      }),
      material({ id: 'm-ovo', codigo: '110000002', descricao: 'Ovo', tipo: 'MATERIA_PRIMA', unidadeDeMedida: 'UN' }),
    ])
  })

  async function escolherBolo() {
    await userEvent.click(await screen.findByRole('combobox', { name: /^Material \*/ }))
    await userEvent.click(await screen.findByRole('option', { name: /Bolo/ }))
  }

  async function componente(descricao: RegExp, quantidade: string, unidade: string) {
    await userEvent.click(ultimo(screen.getAllByRole('combobox', { name: /Material componente/ })))
    await userEvent.click(await screen.findByRole('option', { name: descricao }))
    const quantidades = screen.getAllByLabelText('Qtd')
    await userEvent.type(ultimo(quantidades), quantidade)
    const unidades = screen.getAllByRole('combobox', { name: 'Un.' })
    await userEvent.clear(ultimo(unidades))
    await userEvent.type(ultimo(unidades), unidade)
  }

  it('explica que os componentes somados devem corresponder à quantidade base, com um exemplo', async () => {
    montar()

    expect(await screen.findByText(/Os componentes somados devem corresponder à quantidade base/)).toBeInTheDocument()
  })

  it('avisa, sem bloquear, quando a soma dos componentes difere da quantidade base', async () => {
    montar()
    await escolherBolo()

    await componente(/Farinha/, '500', 'g')

    expect(
      await screen.findByText(/A soma dos componentes \(0,5 KG\) é diferente da quantidade base \(1 KG\)/),
    ).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Criar lista' })).toBeEnabled()
  })

  it('não avisa quando a soma bate com a quantidade base', async () => {
    montar()
    await escolherBolo()

    await componente(/Farinha/, '1000', 'g')

    expect(screen.queryByText(/A soma dos componentes/)).not.toBeInTheDocument()
  })

  it('não avisa quando há componente de outra grandeza (KG com UN não soma)', async () => {
    montar()
    await escolherBolo()
    await componente(/Farinha/, '500', 'g')
    await userEvent.click(screen.getByRole('button', { name: 'Adicionar' }))

    await componente(/Ovo/, '3', 'un')

    expect(screen.queryByText(/A soma dos componentes/)).not.toBeInTheDocument()
  })

  it('ainda cria a lista quando a soma difere: o aviso não bloqueia', async () => {
    cadastrarMock.mockResolvedValue(undefined as never)
    montar()
    await escolherBolo()
    await userEvent.type(screen.getByLabelText(/^Versão/), 'v1')
    await componente(/Farinha/, '500', 'g')
    await screen.findByText(/A soma dos componentes/)

    await userEvent.click(screen.getByRole('button', { name: 'Criar lista' }))

    await waitFor(() => expect(cadastrarMock).toHaveBeenCalled())
    expect(cadastrarMock.mock.calls[0][0].itens[0]).toMatchObject({
      materialComponenteId: 'm-farinha',
      quantidadePlanejada: 500,
      unidadeDeMedida: 'G',
    })
  })
})

describe('CriarListaTecnicaDialog: versão sugerida', () => {
  const versoesDaViga = [listaTecnica({ id: 'l-1', versao: 'v1' }), listaTecnica({ id: 'l-2', versao: 'v2' })]

  beforeEach(() => {
    cadastrarMock.mockReset()
    vi.mocked(listarUnidades).mockResolvedValue([])
    vi.mocked(listarMateriais).mockResolvedValue([
      material({ id: 'm-viga', codigo: '103000001', descricao: 'Viga metálica' }),
      material({ id: 'm-chapa', codigo: '105000001', descricao: 'Chapa dobrada', tipo: 'SEMIACABADO' }),
    ])
    vi.mocked(listarListasTecnicas).mockImplementation(async (id) => (id === 'm-viga' ? versoesDaViga : []))
  })

  async function escolher(descricao: RegExp) {
    await userEvent.click(await screen.findByRole('combobox', { name: /^Material \*/ }))
    await userEvent.click(await screen.findByRole('option', { name: descricao }))
  }

  it('material que já tem v1 e v2: a versão vem preenchida com a próxima (v3) e o usuário vê qual será', async () => {
    montar()

    await escolher(/Viga/)

    await waitFor(() => expect(screen.getByLabelText(/^Versão/)).toHaveValue('v3'))
    expect(screen.getByText('Próxima versão deste material: v3.')).toBeInTheDocument()
  })

  it('material sem nenhuma versão: sugere v1', async () => {
    montar()

    await escolher(/Chapa/)

    await waitFor(() => expect(screen.getByLabelText(/^Versão/)).toHaveValue('v1'))
    expect(screen.getByText('Próxima versão deste material: v1.')).toBeInTheDocument()
  })

  it('versões com rótulo livre (sem o padrão vN) não geram sugestão: o campo fica para o usuário digitar', async () => {
    vi.mocked(listarListasTecnicas).mockResolvedValue([listaTecnica({ id: 'l-9', versao: 'rev-a' })])
    montar()

    await escolher(/Viga/)

    await waitFor(() => expect(listarListasTecnicas).toHaveBeenCalledWith('m-viga'))
    expect(screen.getByLabelText(/^Versão/)).toHaveValue('')
    expect(screen.queryByText(/Próxima versão deste material/)).not.toBeInTheDocument()
  })

  it('trocar de material sem ter mexido na versão recalcula a sugestão', async () => {
    montar()
    await escolher(/Viga/)
    await waitFor(() => expect(screen.getByLabelText(/^Versão/)).toHaveValue('v3'))

    await escolher(/Chapa/)

    await waitFor(() => expect(screen.getByLabelText(/^Versão/)).toHaveValue('v1'))
  })

  it('o que o usuário digitou na versão não é sobrescrito ao trocar de material', async () => {
    montar()
    await escolher(/Viga/)
    await waitFor(() => expect(screen.getByLabelText(/^Versão/)).toHaveValue('v3'))
    await userEvent.clear(screen.getByLabelText(/^Versão/))
    await userEvent.type(screen.getByLabelText(/^Versão/), 'v3-rev-a')

    await escolher(/Chapa/)

    await waitFor(() => expect(listarListasTecnicas).toHaveBeenCalledWith('m-chapa'))
    expect(screen.getByLabelText(/^Versão/)).toHaveValue('v3-rev-a')
  })

  it('sem a permissão de ver todas as listas não consulta nem sugere (listas em revisão poderiam estar escondidas)', async () => {
    renderizarTela(<CriarListaTecnicaDialog aberto onFechar={vi.fn()} />, {
      permissoes: ['LISTA_CADASTRAR', 'LISTA_VISUALIZAR_ATIVAS', 'MATERIAL_VISUALIZAR'],
    })

    await escolher(/Viga/)

    expect(listarListasTecnicas).not.toHaveBeenCalled()
    expect(screen.getByLabelText(/^Versão/)).toHaveValue('')
  })
})
