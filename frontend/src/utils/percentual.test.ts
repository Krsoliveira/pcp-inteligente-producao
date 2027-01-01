import { describe, expect, it } from 'vitest'
import { formatarPercentual, lerPercentual } from './percentual'

describe('lerPercentual', () => {
  it.each([
    ['5', 5],
    ['7,5', 7.5],
    ['7.25', 7.25],
    [' 0 ', 0],
    ['1000', 1000],
  ])('lê %s', (texto, esperado) => {
    expect(lerPercentual(texto)).toBe(esperado)
  })

  it('vazio é ausência de filtro', () => expect(lerPercentual('  ')).toBeNull())

  it.each(['1.000', '1001', '-1', 'abc', '5%', '1e3'])('recusa %s', (texto) => expect(lerPercentual(texto)).toBeNaN())
})

describe('formatarPercentual', () => {
  it('usa vírgula e, quando pedido, o sinal', () => {
    expect(formatarPercentual(7.5)).toBe('7,5%')
    expect(formatarPercentual(4, true)).toBe('+4%')
    expect(formatarPercentual(-5, true)).toBe('-5%')
    expect(formatarPercentual(0, true)).toBe('0%')
  })
})
