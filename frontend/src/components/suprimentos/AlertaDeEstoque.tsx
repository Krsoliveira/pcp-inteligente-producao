import { Link as RouterLink } from 'react-router-dom'
import Alert from '@mui/material/Alert'
import Link from '@mui/material/Link'
import WarningAmberIcon from '@mui/icons-material/WarningAmber'
import { useQuery } from '@tanstack/react-query'
import { consultarResumoEstoque } from '../../api/estoque'

/** Aviso de materiais vencendo, abaixo do mínimo e matérias-primas sem saldo; vem do resumo calculado no servidor. */
export function AlertaDeEstoque() {
  const { data } = useQuery({ queryKey: ['estoque', 'resumo'], queryFn: consultarResumoEstoque })

  if (!data) return null
  const { materiaisVencendo: vencendo, materiasPrimasSemSaldo: semSaldo, materiaisAbaixoDoMinimo: abaixo } = data
  if (vencendo === 0 && semSaldo === 0 && abaixo === 0) return null

  return (
    <Alert severity="warning" icon={<WarningAmberIcon />} sx={{ mb: 2 }}>
      {vencendo > 0 &&
        `${vencendo} ${vencendo === 1 ? 'material tem lote' : 'materiais têm lotes'} vencendo em até 30 dias. `}
      {vencendo > 0 && (
        <>
          <Link component={RouterLink} to="/lotes/resultados?vencendo=true" color="inherit">
            Ver lotes vencendo
          </Link>
          {'. '}
        </>
      )}
      {abaixo > 0 && `${abaixo} ${abaixo === 1 ? 'material está' : 'materiais estão'} abaixo do mínimo. `}
      {abaixo > 0 && (
        <>
          <Link component={RouterLink} to="/estoque/resultados?abaixoDoMinimo=true" color="inherit">
            Ver materiais abaixo do mínimo
          </Link>
          {'. '}
        </>
      )}
      {semSaldo > 0 &&
        `${semSaldo} ${semSaldo === 1 ? 'matéria-prima está' : 'matérias-primas estão'} sem saldo disponível.`}
    </Alert>
  )
}
