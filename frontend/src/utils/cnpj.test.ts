import { describe, expect, it } from 'vitest'
import { cnpjSemPontuacao, formatarCnpj, temFormatoDeCnpj } from './cnpj'

describe('cnpj', () => {
  it('tira a pontuação e os espaços e passa para maiúsculas', () => {
    expect(cnpjSemPontuacao(' 12.abc.345/01de-35 ')).toBe('12ABC34501DE35')
  })

  it.each([
    ['12ABC34501DE35', true],
    ['11222333000181', true],
    ['12345678909', false],
    ['12ABC34501DEAB', false],
    ['', false],
  ])('%s tem formato de CNPJ: %s', (cnpj, esperado) => {
    expect(temFormatoDeCnpj(cnpj)).toBe(esperado)
  })

  it('mostra com pontuação, e deixa como está o que não tem 14 caracteres', () => {
    expect(formatarCnpj('12ABC34501DE35')).toBe('12.ABC.345/01DE-35')
    expect(formatarCnpj('123')).toBe('123')
  })
})
