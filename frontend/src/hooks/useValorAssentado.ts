import { useEffect, useState } from 'react'

const ESPERA_MS = 300

/** O valor depois que ele para de mudar: a busca enquanto se digita vira uma consulta, não uma por tecla. */
export function useValorAssentado<T>(valor: T, espera = ESPERA_MS): T {
  const [assentado, setAssentado] = useState(valor)
  useEffect(() => {
    const relogio = setTimeout(() => setAssentado(valor), espera)
    return () => clearTimeout(relogio)
  }, [valor, espera])
  return assentado
}
