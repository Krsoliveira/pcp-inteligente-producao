import { describe, expect, it, vi } from 'vitest'
import { pagina } from '../test/fabricas'
import { MAXIMO_DE_ITENS, buscarTodasAsPaginas } from './todasAsPaginas'

const itens = Array.from({ length: 250 }, (_, i) => `item-${i}`)
const servidor = (lista: string[]) =>
  vi.fn(async (p: { pagina: number; tamanho: number }) =>
    pagina(lista.slice(p.pagina * p.tamanho, (p.pagina + 1) * p.tamanho), { total: lista.length }),
  )
const identificar = (item: string) => item

describe('buscarTodasAsPaginas', () => {
  it('junta todas as páginas na ordem do servidor e avisa o andamento', async () => {
    const consultar = servidor(itens)
    const aoAvancar = vi.fn()

    expect(await buscarTodasAsPaginas({ consultar, identificar, aoAvancar })).toEqual(itens)
    expect(consultar.mock.calls.map(([p]) => p)).toEqual([0, 1, 2].map((n) => ({ pagina: n, tamanho: 100 })))
    expect(aoAvancar.mock.calls).toEqual([
      [100, 250],
      [200, 250],
      [250, 250],
    ])
  })

  it.each([0, 100])('com %i itens faz uma consulta só', async (quantidade) => {
    const consultar = servidor(itens.slice(0, quantidade))

    expect(await buscarTodasAsPaginas({ consultar, identificar })).toHaveLength(quantidade)
    expect(consultar).toHaveBeenCalledTimes(1)
  })

  it('acima do limite, para na primeira página e pede para filtrar', async () => {
    const consultar = vi.fn(async () => pagina(itens.slice(0, 100), { total: MAXIMO_DE_ITENS + 1 }))

    await expect(buscarTodasAsPaginas({ consultar, identificar })).rejects.toThrow('A pesquisa passa de 5.000 linhas')
    expect(consultar).toHaveBeenCalledTimes(1)
  })

  it.each([
    ['o total muda', pagina(itens.slice(100, 200), { total: 249 })],
    ['um item troca de página e sai repetido', pagina(itens.slice(99, 199), { total: 250 })],
    ['a página vem vazia antes do fim', pagina<string>([], { total: 250 })],
  ])('falha quando %s no meio da busca', async (_, segunda) => {
    const consultar = vi
      .fn()
      .mockResolvedValueOnce(pagina(itens.slice(0, 100), { total: 250 }))
      .mockResolvedValue(segunda)

    await expect(buscarTodasAsPaginas({ consultar, identificar })).rejects.toThrow(
      'Os dados mudaram durante a exportação',
    )
  })
})
