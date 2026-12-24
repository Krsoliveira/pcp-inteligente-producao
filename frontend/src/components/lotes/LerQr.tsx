import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import Alert from '@mui/material/Alert'
import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import Dialog from '@mui/material/Dialog'
import DialogActions from '@mui/material/DialogActions'
import DialogContent from '@mui/material/DialogContent'
import DialogTitle from '@mui/material/DialogTitle'
import TextField from '@mui/material/TextField'
import Typography from '@mui/material/Typography'
import QrCodeScannerIcon from '@mui/icons-material/QrCodeScanner'
import { useCameraDeQr, type EstadoDaCamera } from '../../hooks/useCameraDeQr'
import { loteDaEtiqueta } from '../../utils/enderecoDoLote'
import { montarBusca } from '../../utils/url'

const MENSAGEM_DA_FALHA: Partial<Record<EstadoDaCamera, string>> = {
  negada: 'O navegador não liberou a câmera. Permita o uso dela nas configurações do site e abra esta janela de novo.',
  ausente: 'Nenhuma câmera disponível neste aparelho.',
  falhou: 'Não foi possível usar a câmera. Veja se outro programa está com ela aberta e tente de novo.',
}

/** Botão que abre a câmera para ler a etiqueta e ir direto ao lote (ADR-0049). */
export function LerQr() {
  const [aberto, setAberto] = useState(false)
  return (
    <>
      <Button variant="outlined" startIcon={<QrCodeScannerIcon />} onClick={() => setAberto(true)}>
        Ler QR
      </Button>
      {aberto && <LerQrDialog onFechar={() => setAberto(false)} />}
    </>
  )
}

function LerQrDialog({ onFechar }: { onFechar: () => void }) {
  const navigate = useNavigate()
  const [numero, setNumero] = useState('')
  const [qrDeFora, setQrDeFora] = useState(false)

  const { videoRef, estado } = useCameraDeQr((texto) => {
    const loteId = loteDaEtiqueta(texto)
    if (loteId === null) {
      setQrDeFora(true)
      return
    }
    onFechar()
    navigate(`/lotes/${loteId}`)
  })
  const falha = MENSAGEM_DA_FALHA[estado]

  const procurar = () => {
    onFechar()
    navigate({ pathname: '/lotes/resultados', search: montarBusca({ busca: numero.trim() }) })
  }

  return (
    <Dialog open onClose={onFechar} fullWidth maxWidth="xs" aria-labelledby="titulo-ler-qr">
      <DialogTitle id="titulo-ler-qr">Ler QR da etiqueta</DialogTitle>
      <DialogContent>
        {falha ? (
          <Alert severity="warning">{falha}</Alert>
        ) : (
          <>
            <Box
              component="video"
              ref={videoRef}
              muted
              playsInline
              aria-label="Imagem da câmera"
              sx={{
                display: 'block',
                width: '100%',
                aspectRatio: '4 / 3',
                objectFit: 'cover',
                borderRadius: 1,
                bgcolor: 'action.disabledBackground',
              }}
            />
            <Typography variant="body2" role="status" sx={{ color: 'text.secondary', mt: 1 }}>
              {estado === 'abrindo' ? 'Abrindo a câmera…' : 'Aponte para o QR code da etiqueta. O lote abre sozinho.'}
            </Typography>
            {qrDeFora && (
              <Alert severity="warning" sx={{ mt: 1 }}>
                Este QR code não é de uma etiqueta deste sistema.
              </Alert>
            )}
          </>
        )}
        <Box
          component="form"
          onSubmit={(e) => {
            e.preventDefault()
            if (numero.trim() !== '') procurar()
          }}
          sx={{ display: 'flex', alignItems: 'center', gap: 1, mt: 2.5 }}
        >
          <TextField
            size="small"
            fullWidth
            label="Número do lote"
            value={numero}
            onChange={(e) => setNumero(e.target.value)}
          />
          <Button type="submit" variant="outlined" disabled={numero.trim() === ''}>
            Procurar
          </Button>
        </Box>
      </DialogContent>
      <DialogActions>
        <Button onClick={onFechar}>Fechar</Button>
      </DialogActions>
    </Dialog>
  )
}
