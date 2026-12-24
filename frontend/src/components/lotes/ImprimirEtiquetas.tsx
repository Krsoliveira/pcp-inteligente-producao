import { useState } from 'react'
import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import Typography from '@mui/material/Typography'
import QrCodeIcon from '@mui/icons-material/QrCode2'
import { contagem } from '../../utils/formatacao'
import type { Lote, Material } from '../../types'
import { EtiquetasDosLotesDialog } from './EtiquetaDoLote'

interface ImprimirEtiquetasProps {
  /** Os lotes marcados, na ordem em que as etiquetas devem sair. */
  lotes: Lote[]
  /** De onde vem o material quando o próprio lote não o traz. */
  materialPorId?: Map<string, Material>
}

/** Quantos lotes estão marcados e o botão que imprime a etiqueta de cada um. */
export function ImprimirEtiquetas({ lotes, materialPorId }: ImprimirEtiquetasProps) {
  const [aberto, setAberto] = useState(false)
  return (
    <Box sx={{ display: 'flex', alignItems: 'center', gap: 2, flexWrap: 'wrap' }}>
      <Button
        size="small"
        variant="outlined"
        startIcon={<QrCodeIcon />}
        disabled={lotes.length === 0}
        onClick={() => setAberto(true)}
      >
        {lotes.length === 0 ? 'Imprimir etiquetas' : `Imprimir etiquetas (${lotes.length})`}
      </Button>
      <Typography variant="caption" role="status" sx={{ color: 'text.secondary' }}>
        {lotes.length === 0
          ? 'Marque os lotes para imprimir as etiquetas.'
          : contagem(lotes.length, 'lote marcado', 'lotes marcados')}
      </Typography>
      <EtiquetasDosLotesDialog
        etiquetas={lotes.map((lote) => ({ lote, material: materialPorId?.get(lote.materialId) }))}
        aberto={aberto}
        onFechar={() => setAberto(false)}
      />
    </Box>
  )
}
