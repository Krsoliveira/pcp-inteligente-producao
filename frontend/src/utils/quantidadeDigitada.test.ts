import { describe, expect, it } from 'vitest'
import { lerQuantidadeDigitada, paraDigitar } from './quantidadeDigitada'

describe('lerQuantidadeDigitada', () => {
  it.each([
    ['500', 500],
    [' 12,5 ', 12.5],
    ['0,0001', 0.0001],
    ['1.500,5', 1500.5],
    ['1.500.000', 1_500_000],
    ['1.5', 1.5],
    ['0.500', 0.5],
    ['1500.250', 1500.25],
    ['1,500', 1.5],
    ['99999999,9999', 99_999_999.9999],
  ])('CA-11: lê %s', (texto, valor) => expect(lerQuantidadeDigitada(texto)).toEqual({ valor }))

  it.each([
    ['1.500', '1500 ou 1,5'],
    ['12.345', '12345 ou 12,345'],
  ])('CA-11: recusa %s e mostra as duas leituras', (texto, leituras) => {
    expect(lerQuantidadeDigitada(texto)).toEqual({
      erro: `"${texto}" pode ser lido de dois jeitos. Escreva ${leituras}.`,
    })
  })

  it.each([
    ['', 'Informe a quantidade.'],
    ['0', 'A quantidade precisa ser maior que zero.'],
    ['0,00', 'A quantidade precisa ser maior que zero.'],
    ['1,23456', 'Use até 4 casas decimais.'],
    ['123456789', 'Use até 8 dígitos antes da vírgula.'],
  ])('recusa "%s"', (texto, erro) => expect(lerQuantidadeDigitada(texto)).toEqual({ erro }))

  it.each(['-5', 'abc', '1e3', '5 kg', '1,5,2', '1.50,5', '15.00.000'])('recusa o que não é número: %s', (texto) => {
    expect(lerQuantidadeDigitada(texto)).toEqual({ erro: 'Use só números, com vírgula para os decimais. Ex.: 1500,5.' })
  })
})

describe('paraDigitar', () => {
  it('o valor preenchido no campo é lido de volta igual', () => {
    for (const valor of [1500, 1500.5, 0.0001, 99_999_999.9999])
      expect(lerQuantidadeDigitada(paraDigitar(valor))).toEqual({ valor })
  })
  it('sem valor, campo vazio', () => expect(paraDigitar(null)).toBe(''))
})
