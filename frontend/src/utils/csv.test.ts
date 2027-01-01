import { describe, expect, it } from 'vitest'
import { montarCsv, type CelulaCsv } from './csv'

const celula = (valor: CelulaCsv) => montarCsv(['A'], [[valor]]).split('\r\n')[1]

describe('montarCsv', () => {
  it('começa com a marca de UTF-8, separa por ponto e vírgula e termina cada linha', () => {
    expect(
      montarCsv(
        ['Código', 'Saldo'],
        [
          ['103', 1.5],
          ['105', null],
        ],
      ),
    ).toBe('\uFEFFCódigo;Saldo\r\n103;1,5\r\n105;\r\n')
  })

  it('número usa vírgula decimal, sem separador de milhar, e negativo continua número', () => {
    expect(celula(1234567.0891)).toBe('1234567,0891')
    expect(celula(0.0001)).toBe('0,0001')
    expect(celula(-2)).toBe('-2')
    expect(celula(0)).toBe('0')
  })

  it.each(['=1+1', '+1', '-1', '@SOMA(A1)', '\t=1'])('texto %j não vira fórmula no Excel', (texto) => {
    expect(celula(texto)).toBe(`'${texto}`)
  })

  it('texto com separador, aspas ou quebra de linha vai entre aspas', () => {
    expect(celula('Chapa; 3mm')).toBe('"Chapa; 3mm"')
    expect(celula('Tubo 2"')).toBe('"Tubo 2"""')
    expect(montarCsv(['A'], [['a\nb']])).toContain('"a\nb"')
    expect(celula('=A1;B1')).toBe('"\'=A1;B1"')
  })
})
