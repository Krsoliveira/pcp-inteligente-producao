import { useEffect, useEffectEvent, useRef, useState } from 'react'

export type EstadoDaCamera = 'abrindo' | 'lendo' | 'negada' | 'ausente' | 'falhou'

/** Cerca de sete leituras por segundo: parece imediato e deixa o celular folgado entre uma e outra. */
const INTERVALO_ENTRE_LEITURAS_MS = 150

/** `ideal` não recusa: num notebook, sem câmera traseira, abre a que houver. */
const CAMERA_TRASEIRA: MediaStreamConstraints = {
  audio: false,
  video: { facingMode: { ideal: 'environment' }, width: { ideal: 1280 }, height: { ideal: 720 } },
}

function estadoDaFalha(falha: unknown): EstadoDaCamera {
  const nome = falha instanceof Error ? falha.name : ''
  if (nome === 'NotAllowedError' || nome === 'SecurityError') return 'negada'
  if (nome === 'NotFoundError') return 'ausente'
  return 'falhou'
}

/**
 * Abre a câmera enquanto o componente está na tela e avisa cada QR code lido. As imagens são lidas aqui mesmo e
 * descartadas; ao sair, a câmera é desligada.
 */
export function useCameraDeQr(aoLer: (texto: string) => void) {
  const videoRef = useRef<HTMLVideoElement>(null)
  const [estado, setEstado] = useState<EstadoDaCamera>('abrindo')
  const avisarLeitura = useEffectEvent(aoLer)

  useEffect(() => {
    let saiu = false
    let fluxo: MediaStream | undefined
    let leituras: ReturnType<typeof setInterval> | undefined
    const desligar = () => {
      clearInterval(leituras)
      fluxo?.getTracks().forEach((faixa) => faixa.stop())
    }

    const abrir = async () => {
      // Sem HTTPS o navegador nem oferece a câmera.
      if (!navigator.mediaDevices?.getUserMedia) {
        setEstado('ausente')
        return
      }
      try {
        fluxo = await navigator.mediaDevices.getUserMedia(CAMERA_TRASEIRA)
        const { criarLeitorDeVideo } = await import('../utils/leitorDeQr')
        const video = videoRef.current
        // A pessoa pode fechar a janela antes de responder ao pedido de permissão.
        if (saiu || !video) {
          desligar()
          return
        }
        video.srcObject = fluxo
        await video.play()
        if (saiu) return
        const ler = criarLeitorDeVideo(video)
        leituras = setInterval(() => {
          const texto = ler()
          if (texto !== null) avisarLeitura(texto)
        }, INTERVALO_ENTRE_LEITURAS_MS)
        setEstado('lendo')
      } catch (falha) {
        desligar()
        if (!saiu) setEstado(estadoDaFalha(falha))
      }
    }
    void abrir()

    return () => {
      saiu = true
      desligar()
    }
  }, [])

  return { videoRef, estado }
}
