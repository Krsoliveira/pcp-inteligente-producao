import { getDocument } from 'pdfjs-dist/legacy/build/pdf.mjs'

export interface PaginaLida {
  /** Os textos na ordem em que foram escritos, sem os espaços que o leitor inventa entre eles. */
  textos: string[]
  largura: number
  altura: number
}

const comoBytes = (arquivo: Blob) =>
  new Promise<Uint8Array>((ok, falha) => {
    const leitor = new FileReader()
    leitor.onload = () => ok(new Uint8Array(leitor.result as ArrayBuffer))
    leitor.onerror = () => falha(leitor.error)
    leitor.readAsArrayBuffer(arquivo)
  })

/** Abre o PDF com um leitor independente de quem o gerou: confere o que uma pessoa leria, e não o que foi pedido. */
export async function lerPdf(arquivo: Blob): Promise<PaginaLida[]> {
  const documento = await getDocument({ data: await comoBytes(arquivo) }).promise
  const paginas: PaginaLida[] = []
  for (let n = 1; n <= documento.numPages; n++) {
    const pagina = await documento.getPage(n)
    const { width: largura, height: altura } = pagina.getViewport({ scale: 1 })
    const { items } = await pagina.getTextContent()
    paginas.push({ textos: items.flatMap((i) => ('str' in i && i.str.trim() !== '' ? [i.str] : [])), largura, altura })
  }
  return paginas
}
