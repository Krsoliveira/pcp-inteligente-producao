import { describe, expect, it } from 'vitest'
import { consumoPrevisto } from './consumoPrevisto'

describe('consumoPrevisto', () => {
  it('com base 1 e 2 kg do componente, 10 unidades consomem 20 kg', () => {
    expect(consumoPrevisto(2, 1, 10)).toBe(20)
  })

  // Os mesmos exemplos de ListaTecnicaTest (backend): as duas contas precisam dar o mesmo resultado.
  it.each([
    [200, 100, 50, 100],
    [200, 1, 50, 10000],
    [200, 100, 1, 2],
    [1, 3, 1, 0.3333],
    [1, 3, 2, 0.6667],
  ])('%d por base %d numa ordem de %d dá %d, como no servidor', (item, base, ordem, esperado) => {
    expect(consumoPrevisto(item, base, ordem)).toBe(esperado)
  })

  it('o meio exato arredonda para cima, sem erro de ponto flutuante', () => {
    expect(consumoPrevisto(0.0001, 2, 1)).toBe(0.0001)
    expect(consumoPrevisto(2.0101, 2, 1)).toBe(1.0051)
  })

  it('abaixo do meio arredonda para zero', () => {
    expect(consumoPrevisto(0.0001, 3, 1)).toBe(0)
  })
})
