/** As quantidades têm 4 casas, como no banco. A conta é feita em décimos de milésimo, com inteiros exatos. */
const ESCALA = 10_000

const emInteiro = (quantidade: number) => BigInt(Math.round(quantidade * ESCALA))

/**
 * Quanto de um componente a ordem vai consumir: item × ordem ÷ base, com 4 casas e meio para cima.
 * Repete a conta de `ListaTecnica.quantidadeNecessaria` no servidor (ADR-0027), que é quem grava o valor; se ela mudar lá,
 * mude aqui. Com ponto flutuante, um valor no meio exato arredondaria diferente do servidor.
 */
export function consumoPrevisto(quantidadeDoItem: number, quantidadeBase: number, quantidadeDaOrdem: number): number {
  const base = emInteiro(quantidadeBase)
  const total = emInteiro(quantidadeDoItem) * BigInt(quantidadeDaOrdem) * BigInt(ESCALA)
  return Number((2n * total + base) / (2n * base)) / ESCALA
}
