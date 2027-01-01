import { describe, expect, it } from 'vitest'
import { lerPdf } from '../test/lerPdf'
import { montarPdf, type DocumentoPdf } from './pdf'

const documento = (extras: Partial<DocumentoPdf> = {}): DocumentoPdf => ({
  titulo: 'Consumo de ordens',
  filtros: ['Desvio mínimo de 5%', 'Produto contém "eixo"'],
  emitidoEm: '24/12/2026, 10:30',
  orientacao: 'PAISAGEM',
  colunas: [{ rotulo: 'Ordem' }, { rotulo: 'Descrição' }, { rotulo: 'Consumido', numerica: true }],
  linhas: [['OP-1', 'Aço', '1.234,5']],
  ...extras,
})
const ler = (extras?: Partial<DocumentoPdf>) => lerPdf(montarPdf(documento(extras)))
const descricaoLida = async (descricao: string) => {
  const [{ textos }] = await ler({ colunas: [{ rotulo: 'Descrição' }], linhas: [[descricao]] })
  return textos.slice(textos.indexOf('Descrição') + 1, -1).join(' ')
}

describe('montarPdf', () => {
  it('CA-04: traz título, filtros e emissão, e o conteúdo da tabela', async () => {
    const [{ textos }] = await ler()

    expect(textos).toEqual([
      'Consumo de ordens',
      'Emitido em 24/12/2026, 10:30',
      'Filtros: Desvio mínimo de 5% · Produto contém "eixo"',
      'Ordem',
      'Descrição',
      'Consumido',
      'OP-1',
      'Aço',
      '1.234,5',
      'Página 1 de 1',
    ])
  })

  it('sem filtros, diz que não há nenhum', async () => {
    expect((await ler({ filtros: [] }))[0].textos).toContain('Filtros: nenhum')
  })

  it('CA-01, CA-04: com várias páginas, todas têm cabeçalho e número, e nenhuma linha falta nem muda de lugar', async () => {
    const linhas = Array.from({ length: 200 }, (_, i) => [`OP-${i}`, `Peça ${i}`, String(i)])

    const paginas = await ler({ linhas })

    expect(paginas.length).toBeGreaterThan(2)
    paginas.forEach(({ textos }, i) => {
      expect(textos).toEqual(
        expect.arrayContaining(['Ordem', 'Descrição', 'Consumido', `Página ${i + 1} de ${paginas.length}`]),
      )
      expect(textos.includes('Consumo de ordens')).toBe(i === 0)
    })
    expect(paginas.flatMap(({ textos }) => textos.filter((t) => t.startsWith('OP-')))).toEqual(
      linhas.map(([ordem]) => ordem),
    )
  })

  it.each(['Ø40 × 3 ≥ 10 µm', 'Ação “à prova” – 25 °C ± 0,5 ½ nº 2ª', 'Eixo\u00a0R50'])(
    'CA-05: %j sai como foi escrito',
    async (texto) => {
      // O micro e a letra grega mi têm o mesmo desenho na fonte, e o leitor devolve sempre a letra.
      expect((await descricaoLida(texto)).replace(/\s/g, ' ')).toBe(texto.replace(/\s/g, ' ').replace('µ', 'μ'))
    },
  )

  it('CA-05: acento em dois caracteres sai como um só', async () => {
    expect(await descricaoLida('Ac\u0327a\u0303o')).toBe('Ação')
  })

  it('CA-05: caractere que a fonte não tem vira "?", em vez de sumir', async () => {
    expect(await descricaoLida('Tubo ⌀20 漢 🔩 fim')).toBe('Tubo ?20 ? ? fim')
  })

  it('CA-05: descrição longa aparece inteira, em mais linhas', async () => {
    const longa = Array.from({ length: 120 }, (_, i) => `parte${i}`).join(' ')
    expect(await descricaoLida(longa)).toBe(longa)
    const semEspaco = 'X'.repeat(600)
    expect((await descricaoLida(semEspaco)).replace(/ /g, '')).toBe(semEspaco)
  })

  it('CA-02: a página segue a orientação escolhida, em A4', async () => {
    const [paisagem] = await ler()
    const [retrato] = await ler({ orientacao: 'RETRATO' })
    expect([Math.round(paisagem.largura), Math.round(paisagem.altura)]).toEqual([842, 595])
    expect([Math.round(retrato.largura), Math.round(retrato.altura)]).toEqual([595, 842])
  })
})
