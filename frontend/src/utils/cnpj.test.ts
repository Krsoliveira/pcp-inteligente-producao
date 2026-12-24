import { describe, expect, it } from 'vitest'
import { formatarCnpj } from './cnpj'

describe('cnpj', () => {
  it('mostra com pontuação, e deixa como está o que não tem 14 caracteres', () => {
    expect(formatarCnpj('12ABC34501DE35')).toBe('12.ABC.345/01DE-35')
    expect(formatarCnpj('123')).toBe('123')
  })
})
