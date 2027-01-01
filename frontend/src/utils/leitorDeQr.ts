// Só as peças do leitor: o índice da biblioteca traz todos os formatos de código de barras, cinco vezes mais pesado.
import BinaryBitmap from '@zxing/library/esm/core/BinaryBitmap.js'
import Exception from '@zxing/library/esm/core/Exception.js'
import HybridBinarizer from '@zxing/library/esm/core/common/HybridBinarizer.js'
import QRCodeReader from '@zxing/library/esm/core/qrcode/QRCodeReader.js'
import RGBLuminanceSource from '@zxing/library/esm/core/RGBLuminanceSource.js'

const CANAIS = 4

/** Brilho de cada ponto; o verde pesa em dobro, como o olho o percebe. */
function emTonsDeCinza({ data, width, height }: ImageData): Uint8ClampedArray {
  const cinza = new Uint8ClampedArray(width * height)
  for (let i = 0; i < cinza.length; i++) {
    const p = i * CANAIS
    cinza[i] = (data[p] + 2 * data[p + 1] + data[p + 2]) / 4
  }
  return cinza
}

/** O texto do QR code da imagem, ou `null` se não houver um legível. */
export function lerQr(imagem: ImageData): string | null {
  const fonte = new RGBLuminanceSource(emTonsDeCinza(imagem), imagem.width, imagem.height)
  try {
    return new QRCodeReader().decode(new BinaryBitmap(new HybridBinarizer(fonte))).getText()
  } catch (falha) {
    // Quadro sem QR, borrado ou cortado: é o normal enquanto a pessoa aponta a câmera.
    if (falha instanceof Exception) return null
    throw falha
  }
}

/** Lê o quadro que o vídeo mostra agora. Reaproveita a mesma tela, para não alocar uma a cada leitura. */
export function criarLeitorDeVideo(video: HTMLVideoElement): () => string | null {
  const tela = document.createElement('canvas')
  const contexto = tela.getContext('2d', { willReadFrequently: true })
  return () => {
    if (!contexto || video.videoWidth === 0) return null
    tela.width = video.videoWidth
    tela.height = video.videoHeight
    contexto.drawImage(video, 0, 0)
    return lerQr(contexto.getImageData(0, 0, tela.width, tela.height))
  }
}
