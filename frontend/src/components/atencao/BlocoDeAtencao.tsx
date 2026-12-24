import { useId, type ReactNode } from 'react'
import { Link as RouterLink } from 'react-router-dom'
import Alert from '@mui/material/Alert'
import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import Card from '@mui/material/Card'
import Skeleton from '@mui/material/Skeleton'
import Typography from '@mui/material/Typography'
import ArrowForwardIcon from '@mui/icons-material/ArrowForward'
import { mensagemDeErroAoCarregar } from '../../utils/mensagensDeErro'

export interface CasoDeAtencao {
  chave: string
  titulo: string
  /** Sem destino, o título é só texto (o perfil não abre a tela). */
  para?: string
  detalhe: string
  /** O que torna o caso urgente: dias de atraso, prazo ou tamanho do desvio. */
  urgencia: string
  cor: string
}

interface BlocoDeAtencaoProps {
  titulo: string
  regra: string
  /** Frase para quando não há nenhum caso. */
  vazio: string
  consulta: { isLoading: boolean; isError: boolean; error: unknown }
  total?: number
  casos: CasoDeAtencao[]
  /** Lista completa, com o mesmo filtro e por isso com o mesmo total. */
  verTodos: string
}

/** Um motivo de atenção do dashboard: o total, os casos mais urgentes e o caminho para a lista completa. */
export function BlocoDeAtencao({ titulo, regra, vazio, consulta, total, casos, verTodos }: BlocoDeAtencaoProps) {
  const id = useId()
  let conteudo: ReactNode
  if (consulta.isLoading) conteudo = <Skeleton variant="rounded" height={220} sx={{ m: 2 }} />
  else if (total === undefined)
    conteudo = (
      <Alert severity="error" sx={{ m: 2 }}>
        {mensagemDeErroAoCarregar(consulta.error, 'Não foi possível carregar.')}
      </Alert>
    )
  else if (total === 0)
    conteudo = (
      <Typography variant="body2" sx={{ p: 2, color: 'text.secondary' }}>
        {vazio}
      </Typography>
    )
  else
    conteudo = (
      <Box component="ul" sx={{ listStyle: 'none', m: 0, p: 0 }}>
        {casos.map((caso) => (
          <LinhaDoCaso key={caso.chave} caso={caso} />
        ))}
      </Box>
    )

  return (
    <Card component="section" aria-labelledby={id} sx={{ height: '100%', display: 'flex', flexDirection: 'column' }}>
      <Box sx={{ px: 2, pt: 2, pb: 1.5, borderBottom: '1px solid', borderColor: 'divider' }}>
        <Typography id={id} variant="subtitle1" component="h3" sx={{ fontWeight: 600 }}>
          {titulo}
          {total === undefined ? '' : ` (${total.toLocaleString('pt-BR')})`}
        </Typography>
        <Typography variant="caption" sx={{ color: 'text.secondary' }}>
          {regra}
        </Typography>
      </Box>
      {conteudo}
      {!!total && (
        <Box sx={{ mt: 'auto', p: 1 }}>
          <Button
            component={RouterLink}
            to={verTodos}
            size="small"
            endIcon={<ArrowForwardIcon />}
            aria-label={`Ver a lista completa: ${titulo}`}
          >
            Ver a lista completa
          </Button>
        </Box>
      )}
    </Card>
  )
}

function LinhaDoCaso({ caso }: { caso: CasoDeAtencao }) {
  return (
    <Box
      component="li"
      sx={{
        px: 2,
        py: 1,
        display: 'flex',
        gap: 2,
        justifyContent: 'space-between',
        alignItems: 'center',
        borderBottom: '1px solid',
        borderColor: 'divider',
      }}
    >
      <Box sx={{ minWidth: 0 }}>
        {caso.para ? (
          <Typography
            variant="body2"
            component={RouterLink}
            to={caso.para}
            sx={{
              fontWeight: 600,
              color: 'primary.main',
              textDecoration: 'none',
              '&:hover': { textDecoration: 'underline' },
            }}
          >
            {caso.titulo}
          </Typography>
        ) : (
          <Typography variant="body2" sx={{ fontWeight: 600 }}>
            {caso.titulo}
          </Typography>
        )}
        <Typography variant="caption" sx={{ display: 'block', color: 'text.secondary', overflowWrap: 'anywhere' }}>
          {caso.detalhe}
        </Typography>
      </Box>
      <Typography variant="body2" noWrap sx={{ flexShrink: 0, fontWeight: 600, color: caso.cor }}>
        {caso.urgencia}
      </Typography>
    </Box>
  )
}
