import { render } from '@testing-library/react'
import { QRCodeSVG } from 'qrcode.react'
import { describe, expect, it } from 'vitest'
import { enderecoDoLote } from './enderecoDoLote'
import { lerQr } from './leitorDeQr'

const ENDERECO = enderecoDoLote('d027ea11-ef44-4c8a-a91b-ca0fd0f1f951')
const PONTOS_POR_MODULO = 5
const MARGEM = 20

type Imagem = { data: Uint8ClampedArray; width: number; height: number }

function imagemLisa(lado: number, brilho: number): Imagem {
  return { data: new Uint8ClampedArray(lado * lado * 4).fill(brilho), width: lado, height: lado }
}

/** Desenha em pontos o QR que a etiqueta imprime: gerador e leitor são bibliotecas independentes. */
function fotografar(texto: string, { claro = 255, escuro = 0 } = {}): Imagem {
  const { container } = render(<QRCodeSVG value={texto} level="M" marginSize={0} />)
  const modulos = Number(container.querySelector('svg')!.getAttribute('viewBox')!.split(' ')[2])
  const tracos = container.querySelectorAll('path')[1].getAttribute('d')!
  const imagem = imagemLisa(modulos * PONTOS_POR_MODULO + 2 * MARGEM, claro)
  for (const [, x, y, largura] of tracos.matchAll(/M(\d+)[ ,](\d+) ?h(\d+)/g)) {
    for (let l = 0; l < PONTOS_POR_MODULO; l++) {
      for (let c = 0; c < Number(largura) * PONTOS_POR_MODULO; c++) {
        const ponto =
          (MARGEM + Number(y) * PONTOS_POR_MODULO + l) * imagem.width + MARGEM + Number(x) * PONTOS_POR_MODULO + c
        imagem.data.fill(escuro, ponto * 4, ponto * 4 + 3)
      }
    }
  }
  return imagem
}

describe('lerQr', () => {
  it('lê o endereço do lote na etiqueta impressa', () => {
    expect(lerQr(fotografar(ENDERECO) as ImageData)).toBe(ENDERECO)
  })

  it('lê com pouca luz', () => {
    expect(lerQr(fotografar(ENDERECO, { claro: 90, escuro: 30 }) as ImageData)).toBe(ENDERECO)
  })

  it('devolve null quando não há QR na imagem', () => {
    expect(lerQr(imagemLisa(200, 128) as ImageData)).toBeNull()
  })

  it('devolve null quando o QR está cortado', () => {
    const inteira = fotografar(ENDERECO)
    const metade = { ...inteira, height: 80, data: inteira.data.slice(0, 80 * inteira.width * 4) }
    expect(lerQr(metade as ImageData)).toBeNull()
  })
})
