import regular from '@expo-google-fonts/roboto/400Regular/Roboto_400Regular.ttf?inline'
import negrito from '@expo-google-fonts/roboto/500Medium/Roboto_500Medium.ttf?inline'
import { jsPDF } from 'jspdf'
import autoTable from 'jspdf-autotable'

// Traz a biblioteca e a fonte: importe só sob demanda (`await import`), para não pesar na abertura das telas.

export type Orientacao = 'RETRATO' | 'PAISAGEM'

export interface DocumentoPdf {
  titulo: string
  /** Uma linha por filtro aplicado. */
  filtros: string[]
  emitidoEm: string
  orientacao: Orientacao
  colunas: { rotulo: string; numerica?: boolean }[]
  linhas: string[][]
}

const FONTE = 'Roboto'
const MARGEM = 10
const TAMANHO_DO_TITULO = 14
const TAMANHO_DO_TEXTO = 8
const TAMANHO_DA_TABELA = 7
const ALTURA_DA_LINHA = 4
const FUNDO_DO_CABECALHO: [number, number, number] = [230, 233, 240]
const COR_DO_TEXTO = 20
const SEM_DESENHO_NA_FONTE = '?'

type FonteComDesenhos = { metadata: { characterToGlyph: (codigo: number) => number } }

const base64 = (dataUrl: string) => dataUrl.slice(dataUrl.indexOf(',') + 1)

/** As fontes padrão do PDF trocam "≥" e outros símbolos por letras sem avisar; a incorporada os desenha certo. */
function incorporarFonte(pdf: jsPDF) {
  for (const [estilo, arquivo] of [
    ['normal', regular],
    ['bold', negrito],
  ] as const) {
    pdf.addFileToVFS(`${FONTE}-${estilo}.ttf`, base64(arquivo))
    pdf.addFont(`${FONTE}-${estilo}.ttf`, FONTE, estilo)
  }
  pdf.setFont(FONTE, 'normal')
}

/** O jsPDF omite em silêncio o caractere que a fonte não tem: aqui ele vira "?", para a falta ficar visível. */
function criarEscrita(pdf: jsPDF) {
  const { metadata } = pdf.getFont() as unknown as FonteComDesenhos
  const temDesenho = new Map<string, boolean>()
  const suportado = (caractere: string) => {
    let tem = temDesenho.get(caractere)
    if (tem === undefined) {
      tem = caractere === '\n' || metadata.characterToGlyph(caractere.codePointAt(0)!) > 0
      temDesenho.set(caractere, tem)
    }
    return tem
  }
  return (texto: string) =>
    Array.from(
      texto
        .normalize('NFC')
        .replace(/\r\n?/g, '\n')
        .replace(/[^\S\n]/g, ' '),
    )
      .map((caractere) => (suportado(caractere) ? caractere : SEM_DESENHO_NA_FONTE))
      .join('')
}

/** Escreve título, filtros e emissão no topo da primeira página e devolve onde a tabela começa. */
function escreverTopo(
  pdf: jsPDF,
  { titulo, filtros, emitidoEm }: DocumentoPdf,
  escrever: (texto: string) => string,
): number {
  let y = MARGEM + ALTURA_DA_LINHA
  pdf.setTextColor(COR_DO_TEXTO).setFont(FONTE, 'bold').setFontSize(TAMANHO_DO_TITULO).text(escrever(titulo), MARGEM, y)
  pdf.setFont(FONTE, 'normal').setFontSize(TAMANHO_DO_TEXTO)
  const largura = pdf.internal.pageSize.getWidth() - 2 * MARGEM
  const textos = [`Emitido em ${emitidoEm}`, `Filtros: ${filtros.length > 0 ? filtros.join(' · ') : 'nenhum'}`]
  y += 2
  for (const linha of textos.flatMap((texto) => pdf.splitTextToSize(escrever(texto), largura) as string[])) {
    y += ALTURA_DA_LINHA
    pdf.text(linha, MARGEM, y)
  }
  return y + ALTURA_DA_LINHA
}

function numerarPaginas(pdf: jsPDF) {
  const total = pdf.getNumberOfPages()
  const { pageSize } = pdf.internal
  pdf.setFont(FONTE, 'normal').setFontSize(TAMANHO_DO_TEXTO).setTextColor(COR_DO_TEXTO)
  for (let pagina = 1; pagina <= total; pagina++) {
    pdf.setPage(pagina)
    pdf.text(`Página ${pagina} de ${total}`, pageSize.getWidth() - MARGEM, pageSize.getHeight() - MARGEM / 2, {
      align: 'right',
    })
  }
}

export function montarPdf(documento: DocumentoPdf): Blob {
  const { colunas, linhas, orientacao, titulo } = documento
  const pdf = new jsPDF({
    orientation: orientacao === 'RETRATO' ? 'portrait' : 'landscape',
    unit: 'mm',
    format: 'a4',
    compress: true,
  })
  incorporarFonte(pdf)
  pdf.setProperties({ title: titulo })
  pdf.setLanguage('pt-BR')
  const escrever = criarEscrita(pdf)

  autoTable(pdf, {
    startY: escreverTopo(pdf, documento, escrever),
    margin: MARGEM,
    head: [
      colunas.map(({ rotulo, numerica }) => ({
        content: escrever(rotulo),
        styles: { halign: numerica ? ('right' as const) : ('left' as const) },
      })),
    ],
    body: linhas.map((linha) => linha.map(escrever)),
    columnStyles: Object.fromEntries(
      colunas.map(({ numerica }, i) => [i, { halign: numerica ? ('right' as const) : ('left' as const) }]),
    ),
    showHead: 'everyPage',
    rowPageBreak: 'avoid',
    theme: 'grid',
    styles: {
      font: FONTE,
      fontSize: TAMANHO_DA_TABELA,
      cellPadding: 1.2,
      textColor: COR_DO_TEXTO,
      overflow: 'linebreak',
    },
    headStyles: { fontStyle: 'bold', fillColor: FUNDO_DO_CABECALHO, textColor: COR_DO_TEXTO },
  })
  numerarPaginas(pdf)
  return pdf.output('blob')
}
