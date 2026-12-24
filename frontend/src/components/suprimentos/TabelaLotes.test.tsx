import { screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { lote } from '../../test/fabricas'
import { renderizarTela } from '../../test/renderizar'
import { diaDaquiA } from '../../utils/formatacao'
import { TabelaLotes } from './TabelaLotes'

describe('TabelaLotes', () => {
  it('cada lote abre por um link de verdade, sem depender do mouse', () => {
    renderizarTela(<TabelaLotes lotes={[lote({ id: 'l-1', numeroLote: 'ACO-1' })]} coluna="origem" />)

    expect(screen.getByRole('link', { name: 'ACO-1' })).toHaveAttribute('href', '/lotes/l-1')
  })

  it.each([
    [0, 'Vence hoje'],
    [1, 'Vence em 1 dia'],
    [30, 'Vence em 30 dias'],
  ])('a %i dias da validade avisa "%s"', (dias, aviso) => {
    renderizarTela(<TabelaLotes lotes={[lote({ dataValidade: diaDaquiA(dias) })]} coluna="origem" />)

    expect(screen.getByLabelText(aviso)).toBeInTheDocument()
  })

  it.each([
    ['VENCIDO', 'Vencido'],
    ['BLOQUEADO', 'Bloqueado'],
  ] as const)('lote %s com a validade passada mostra o status e o aviso', (status, rotulo) => {
    renderizarTela(
      <TabelaLotes lotes={[lote({ status, validadeExpirada: true, dataValidade: diaDaquiA(-3) })]} coluna="origem" />,
    )

    expect(screen.getByText(rotulo)).toBeInTheDocument()
    expect(screen.getByLabelText('Venceu há 3 dias')).toBeInTheDocument()
  })

  it('lote consumido não avisa sobre a validade: não há mais o que usar', () => {
    renderizarTela(
      <TabelaLotes
        lotes={[lote({ status: 'CONSUMIDO', validadeExpirada: true, dataValidade: diaDaquiA(-3) })]}
        coluna="origem"
      />,
    )

    expect(screen.queryByLabelText(/^Venceu/)).not.toBeInTheDocument()
  })
})
