import { describe, expect, it } from 'vitest'
import { enderecoDoLote, loteDaEtiqueta } from './enderecoDoLote'

const ID = 'd027ea11-ef44-4c8a-a91b-ca0fd0f1f951'
const SITE = window.location.origin

describe('loteDaEtiqueta', () => {
  it('reconhece o endereço que a própria etiqueta imprime', () => {
    expect(loteDaEtiqueta(enderecoDoLote(ID))).toBe(ID)
  })

  it.each([
    ['outro site', `https://exemplo.test/lotes/${ID}`],
    ['outro site com o nosso no usuário do endereço', `http://localhost@exemplo.test/lotes/${ID}`],
    ['outra porta', `http://localhost:9999/lotes/${ID}`],
    ['outra tela do sistema', `${SITE}/usuarios/${ID}`],
    ['tela abaixo do lote', `${SITE}/lotes/${ID}/excluir`],
    ['subida de pasta', `${SITE}/lotes/${ID}/../../usuarios`],
    ['id que não é de lote', `${SITE}/lotes/resultados`],
    ['código executável', 'javascript:alert(1)'],
    ['só o caminho', `/lotes/${ID}`],
    ['texto solto', 'LT-0001'],
    ['vazio', ''],
  ])('recusa %s', (_caso, texto) => {
    expect(loteDaEtiqueta(texto)).toBeNull()
  })
})
