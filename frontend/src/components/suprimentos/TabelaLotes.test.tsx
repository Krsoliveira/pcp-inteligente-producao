import { screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { lote } from '../../test/fabricas'
import { renderizarTela } from '../../test/renderizar'
import { dataLocalIso } from '../../utils/formatacao'
import { TabelaLotes } from './TabelaLotes'

describe('TabelaLotes', () => {
  it('cada lote abre por um link de verdade, sem depender do mouse', () => {
    renderizarTela(<TabelaLotes lotes={[lote({ id: 'l-1', numeroLote: 'ACO-1' })]} coluna="origem" />)

    expect(screen.getByRole('link', { name: 'ACO-1' })).toHaveAttribute('href', '/lotes/l-1')
  })

  it.each([[0, 'Vence hoje'], [1, 'Vence em 1 dia'], [30, 'Vence em 30 dias']])('a %i dias da validade avisa "%s"', (dias, aviso) => {
    const validade = new Date()
    validade.setDate(validade.getDate() + dias)
    renderizarTela(<TabelaLotes lotes={[lote({ dataValidade: dataLocalIso(validade.toISOString()) })]} coluna="origem" />)

    expect(screen.getByLabelText(aviso)).toBeInTheDocument()
  })
})
