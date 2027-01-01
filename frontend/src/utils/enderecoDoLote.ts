const CAMINHO_DO_LOTE = /^\/lotes\/([0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12})$/i

/** Endereço que o QR code da etiqueta abre: a tela do lote no próprio sistema (pede login; ADR-0028). */
export function enderecoDoLote(loteId: string): string {
  return `${window.location.origin}/lotes/${loteId}`
}

/**
 * O id do lote de uma etiqueta deste sistema; `null` para qualquer outro texto. Quem lê navega pelo id, nunca pelo
 * endereço lido: um QR colado por outra pessoa não leva a outro site nem a outra tela (ADR-0049).
 */
export function loteDaEtiqueta(textoDoQr: string): string | null {
  if (!URL.canParse(textoDoQr)) return null
  const endereco = new URL(textoDoQr)
  if (endereco.origin !== window.location.origin) return null
  return CAMINHO_DO_LOTE.exec(endereco.pathname)?.[1] ?? null
}
