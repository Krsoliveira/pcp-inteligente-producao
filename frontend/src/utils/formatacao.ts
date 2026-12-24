import type { Lote } from '../types'

/** "YYYY-MM-DD" → "DD/MM/YYYY" (sem conversão de fuso: é uma data de calendário). */
export function formatarData(data: string | null | undefined): string {
  if (!data) return '—'
  const [ano, mes, dia] = data.split('-')
  return `${dia}/${mes}/${ano}`
}

/** Instante ISO (UTC) → "DD/MM/YYYY HH:mm" no fuso do navegador. */
export function formatarDataHora(instante: string | null | undefined): string {
  if (!instante) return '—'
  return new Date(instante).toLocaleString('pt-BR', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  })
}

/** Instante ISO (UTC) → "YYYY-MM-DD" no fuso do navegador — para filtros por dia. */
export function dataLocalIso(instante: string): string {
  const d = new Date(instante)
  const mes = String(d.getMonth() + 1).padStart(2, '0')
  const dia = String(d.getDate()).padStart(2, '0')
  return `${d.getFullYear()}-${mes}-${dia}`
}

/** Hoje no fuso do navegador, em "YYYY-MM-DD". `toISOString` daria o dia em UTC, já o seguinte à noite no Brasil. */
export const hojeIso = () => dataLocalIso(new Date().toISOString())

/** "1 ordem", "2 ordens", "1.234 ordens". */
export const contagem = (total: number, singular: string, plural: string) =>
  `${total.toLocaleString('pt-BR')} ${total === 1 ? singular : plural}`

export function formatarQuantidade(valor: number | null | undefined, unidade?: string): string {
  if (valor == null) return '—'
  const numero = Number(valor).toLocaleString('pt-BR', { maximumFractionDigits: 4 })
  return unidade ? `${numero} ${unidade}` : numero
}

/** O dia que fica a tantos dias de hoje (negativo = passado), em "YYYY-MM-DD". */
export function diaDaquiA(dias: number): string {
  const dia = new Date()
  dia.setDate(dia.getDate() + dias)
  return dataLocalIso(dia.toISOString())
}

/** O mesmo prazo que o servidor usa em "vencendo". */
const DIAS_ALERTA_DE_VENCIMENTO = 30

/** "Vence hoje", "Vence em 1 dia", "Vence em 30 dias". */
export const prazoDeValidade = (dias: number) =>
  dias === 0 ? 'Vence hoje' : `Vence em ${contagem(dias, 'dia', 'dias')}`

/** O aviso de validade do lote, ou `null` quando não há o que avisar: longe de vencer, ou já consumido. */
export function avisoDeValidade(lote: Lote): { texto: string; vencido: boolean } | null {
  const dias = diasAte(lote.dataValidade)
  if (lote.status === 'CONSUMIDO') return null
  if (lote.validadeExpirada) return { texto: `Venceu há ${contagem(Math.max(1, -dias), 'dia', 'dias')}`, vencido: true }
  if (lote.status === 'DISPONIVEL' && dias >= 0 && dias <= DIAS_ALERTA_DE_VENCIMENTO)
    return { texto: prazoDeValidade(dias), vencido: false }
  return null
}

/** Dias corridos de hoje até a data ("YYYY-MM-DD"); negativo se já passou. */
export function diasAte(data: string): number {
  const [ano, mes, dia] = data.split('-').map(Number)
  const alvo = new Date(ano, mes - 1, dia)
  const hoje = new Date()
  hoje.setHours(0, 0, 0, 0)
  return Math.round((alvo.getTime() - hoje.getTime()) / 86_400_000)
}

/** Código de material (9 dígitos) → "103.000.001"; outros formatos passam sem mudança. */
export function formatarCodigoMaterial(codigo: string | null | undefined): string {
  if (!codigo) return '—'
  return /^\d{9}$/.test(codigo) ? `${codigo.slice(0, 3)}.${codigo.slice(3, 6)}.${codigo.slice(6)}` : codigo
}

/** Busca de material tolerante à máscara: "103.000.001", "103000001" e "000001" encontram o mesmo. */
export function codigoMaterialCorresponde(codigo: string, termo: string): boolean {
  const digitos = termo.replace(/\D/g, '')
  return codigo.toLowerCase().includes(termo.toLowerCase()) || (digitos !== '' && codigo.includes(digitos))
}
