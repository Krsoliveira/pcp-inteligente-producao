import { describe, expect, it } from 'vitest'
import { aplicarLayout, chavesMarcadas } from './layoutDeColunas'

const COLUNAS = ['a', 'b', 'c'].map((chave) => ({ chave, rotulo: chave.toUpperCase() }))
const aplicar = (...colunas: string[]) => aplicarLayout(COLUNAS, { colunas })

describe('aplicarLayout', () => {
  it('põe as do layout na frente, na ordem dele, e as demais desmarcadas', () => {
    expect(aplicar('c', 'a').map((c) => [c.chave, c.marcada])).toEqual([
      ['c', true],
      ['a', true],
      ['b', false],
    ])
  })

  it('CA-12: ignora a coluna que não existe mais; se não sobrar nenhuma, valem todas', () => {
    expect(chavesMarcadas(aplicar('antiga', 'b'))).toEqual(['b'])
    expect(chavesMarcadas(aplicar('antiga'))).toEqual(['a', 'b', 'c'])
  })
})
