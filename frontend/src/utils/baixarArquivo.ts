/** Entrega o arquivo ao usuário como download, sem passar pelo servidor. */
export function baixarArquivo(nomeDoArquivo: string, conteudo: Blob) {
  const url = URL.createObjectURL(conteudo)
  const link = document.createElement('a')
  link.href = url
  link.download = nomeDoArquivo
  link.click()
  // No próximo ciclo: liberar na hora cancela o download em alguns navegadores.
  setTimeout(() => URL.revokeObjectURL(url))
}
