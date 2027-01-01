import { useEffect, useRef, useState } from 'react'
import Alert from '@mui/material/Alert'
import Button from '@mui/material/Button'
import Dialog from '@mui/material/Dialog'
import DialogActions from '@mui/material/DialogActions'
import DialogContent from '@mui/material/DialogContent'
import DialogContentText from '@mui/material/DialogContentText'
import DialogTitle from '@mui/material/DialogTitle'
import MenuItem from '@mui/material/MenuItem'
import Skeleton from '@mui/material/Skeleton'
import Stack from '@mui/material/Stack'
import TextField from '@mui/material/TextField'
import Typography from '@mui/material/Typography'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import axios from 'axios'
import { alterarLayout, criarLayout, excluirLayout, listarLayouts } from '../../api/layoutsDeRelatorio'
import type { LayoutDeRelatorio, RelatorioComLayout } from '../../types'
import { ehEdicaoConcorrente, mensagemDeErroDaApi } from '../../utils/mensagensDeErro'
import type { Orientacao } from '../../utils/pdf'
import { NomeDoLayoutDialog } from './NomeDoLayoutDialog'

interface LayoutsSalvosProps {
  relatorio: RelatorioComLayout
  /** As colunas marcadas na janela, na ordem. */
  colunas: string[]
  orientacao: Orientacao
  /** O layout escolhido, como foi lido: a versão dele vai ao servidor, que recusa a edição sobre dados antigos (ADR-0034). */
  escolhido: LayoutDeRelatorio | null
  /** Se as colunas ou a orientação da janela já não são as do layout escolhido. */
  mudou: boolean
  /** Leva o layout para a janela; sem layout, voltam todas as colunas. */
  onAplicar: (layout: LayoutDeRelatorio | null) => void
  /** O escolhido mudou no servidor, mas a janela fica como está. */
  onEscolhido: (layout: LayoutDeRelatorio | null) => void
  desabilitado: boolean
}

type Gravacao = { tipo: 'novo' | 'renomear'; nome: string } | { tipo: 'alteracoes' }

const NAO_EXISTE_MAIS = 'Este layout não existe mais. Ele pode ter sido excluído em outra aba.'
/** A mensagem do servidor fala em "outra pessoa", mas o layout só tem um dono. */
const ALTERADO_EM_OUTRO_LUGAR =
  'Este layout foi alterado em outra aba ou computador. Carregue a versão atual e refaça a alteração.'
const naoExisteMais = (erro: unknown) => axios.isAxiosError(erro) && erro.response?.status === 404

/** Escolhe, salva, renomeia e exclui os layouts da pessoa. Se eles falharem, a exportação continua funcionando. */
export function LayoutsSalvos({
  relatorio,
  colunas,
  orientacao,
  escolhido,
  mudou,
  onAplicar,
  onEscolhido,
  desabilitado,
}: LayoutsSalvosProps) {
  const [dialogo, setDialogo] = useState<'novo' | 'renomear' | 'excluir' | null>(null)
  const [erro, setErro] = useState<string | null>(null)
  const [conflito, setConflito] = useState(false)
  const [aviso, setAviso] = useState('')
  const area = useRef<HTMLDivElement>(null)
  const queryClient = useQueryClient()

  // Ao terminar, o botão que tinha o foco pode ter sumido ou estar desabilitado: sem isto, quem usa teclado sairia da janela.
  useEffect(() => {
    if (dialogo === null && (aviso || erro) && !document.activeElement?.closest('[role=dialog]')) area.current?.focus()
  }, [dialogo, aviso, erro])

  const chave = ['layouts-de-relatorio', relatorio]
  const consulta = useQuery({ queryKey: chave, queryFn: () => listarLayouts(relatorio) })

  const limparAvisos = () => {
    setErro(null)
    setConflito(false)
    setAviso('')
  }
  const abrir = (qual: typeof dialogo) => {
    limparAvisos()
    setDialogo(qual)
  }
  const tratarFalha = (falha: unknown, padrao: string) => {
    if (naoExisteMais(falha)) {
      setDialogo(null)
      onEscolhido(null)
      setErro(NAO_EXISTE_MAIS)
      return
    }
    const concorrente = ehEdicaoConcorrente(falha)
    if (concorrente) setDialogo(null)
    setConflito(concorrente)
    setErro(concorrente ? ALTERADO_EM_OUTRO_LUGAR : mensagemDeErroDaApi(falha, padrao))
  }
  const atualizarLista = () => queryClient.invalidateQueries({ queryKey: chave })

  const gravacao = useMutation({
    mutationFn: (acao: Gravacao) => {
      if (acao.tipo === 'novo') return criarLayout(relatorio, { nome: acao.nome, colunas, orientacao })
      if (!escolhido) throw new Error('Nenhum layout escolhido para alterar.')
      // Renomear não leva junto as mudanças de colunas ainda não salvas.
      const conteudo =
        acao.tipo === 'renomear'
          ? { nome: acao.nome, colunas: escolhido.colunas, orientacao: escolhido.orientacao }
          : { nome: escolhido.nome, colunas, orientacao }
      return alterarLayout(escolhido.id, { ...conteudo, versao: escolhido.versao })
    },
    onMutate: limparAvisos,
    onSuccess: (layout) => {
      onEscolhido(layout)
      setDialogo(null)
      setAviso(`Layout "${layout.nome}" salvo.`)
    },
    onError: (falha) => tratarFalha(falha, 'Não foi possível salvar o layout. Tente novamente.'),
    onSettled: atualizarLista,
  })

  const exclusao = useMutation({
    mutationFn: (layout: LayoutDeRelatorio) => excluirLayout(layout.id),
    onMutate: limparAvisos,
    onSuccess: (_, { nome }) => {
      onEscolhido(null)
      setDialogo(null)
      setAviso(`Layout "${nome}" excluído.`)
    },
    onError: (falha) => tratarFalha(falha, 'Não foi possível excluir o layout. Tente novamente.'),
    onSettled: atualizarLista,
  })

  const recarga = useMutation({
    mutationFn: () => listarLayouts(relatorio),
    onSuccess: (layouts) => {
      queryClient.setQueryData(chave, layouts)
      const atual = layouts.find((l) => l.id === escolhido?.id)
      limparAvisos()
      if (atual) onAplicar(atual)
      else {
        onEscolhido(null)
        setErro(NAO_EXISTE_MAIS)
      }
    },
    onError: (falha) =>
      setErro(mensagemDeErroDaApi(falha, 'Não foi possível carregar a versão atual do layout. Tente novamente.')),
  })

  if (consulta.isPending) return <Skeleton variant="rounded" height={40} aria-label="Carregando os layouts" />
  if (!consulta.data) {
    return (
      <Alert
        severity="warning"
        action={
          <Button color="inherit" size="small" onClick={() => consulta.refetch()} disabled={consulta.isFetching}>
            Tentar de novo
          </Button>
        }
      >
        Não foi possível carregar os seus layouts. Você ainda pode gerar o PDF.
      </Alert>
    )
  }

  // O que acabou de ser salvo pode ainda não estar na lista.
  const layouts =
    escolhido && !consulta.data.some((l) => l.id === escolhido.id) ? [...consulta.data, escolhido] : consulta.data
  const ocupado = desabilitado || gravacao.isPending || exclusao.isPending || recarga.isPending
  const semColunas = colunas.length === 0

  return (
    <Stack
      ref={area}
      role="group"
      aria-label="Layouts salvos"
      tabIndex={-1}
      spacing={1}
      sx={{ outlineOffset: 8, overflowWrap: 'anywhere' }}
    >
      {erro && dialogo === null && (
        <Alert
          severity={conflito ? 'warning' : 'error'}
          sx={{ flexWrap: 'wrap', '& .MuiAlert-message': { flex: '1 1 240px' } }}
          action={
            conflito ? (
              <Button
                color="inherit"
                size="small"
                sx={{ whiteSpace: 'nowrap' }}
                onClick={() => recarga.mutate()}
                disabled={recarga.isPending}
              >
                {recarga.isPending ? 'Carregando…' : 'Carregar versão atual'}
              </Button>
            ) : undefined
          }
        >
          {erro}
        </Alert>
      )}
      {layouts.length === 0 ? (
        <Typography variant="body2" color="text.secondary">
          Nenhum layout salvo. Escolha as colunas e salve para usar de novo.
        </Typography>
      ) : (
        <TextField
          select
          fullWidth
          label="Layout"
          value={escolhido?.id ?? ''}
          disabled={ocupado}
          onChange={(e) => {
            limparAvisos()
            onAplicar(layouts.find((l) => l.id === e.target.value) ?? null)
          }}
          slotProps={{ select: { displayEmpty: true }, inputLabel: { shrink: true } }}
        >
          <MenuItem value="">Nenhum layout</MenuItem>
          {layouts.map((l) => (
            <MenuItem key={l.id} value={l.id} sx={{ whiteSpace: 'normal', overflowWrap: 'anywhere' }}>
              {l.nome}
            </MenuItem>
          ))}
        </TextField>
      )}
      <Stack direction="row" useFlexGap spacing={0.5} sx={{ flexWrap: 'wrap' }}>
        {escolhido && mudou && (
          <Button
            size="small"
            onClick={() => gravacao.mutate({ tipo: 'alteracoes' })}
            disabled={ocupado || conflito || semColunas}
          >
            {gravacao.isPending && dialogo === null ? 'Salvando…' : 'Salvar alterações'}
          </Button>
        )}
        <Button size="small" onClick={() => abrir('novo')} disabled={ocupado || semColunas}>
          {escolhido ? 'Salvar como novo' : 'Salvar layout'}
        </Button>
        {escolhido && (
          <Button size="small" onClick={() => abrir('renomear')} disabled={ocupado || conflito}>
            Renomear
          </Button>
        )}
        {escolhido && (
          <Button size="small" color="error" onClick={() => abrir('excluir')} disabled={ocupado || conflito}>
            Excluir
          </Button>
        )}
      </Stack>
      <Typography role="status" variant="caption" color="text.secondary">
        {aviso}
      </Typography>

      {(dialogo === 'novo' || dialogo === 'renomear') && (
        <NomeDoLayoutDialog
          titulo={dialogo === 'novo' ? 'Salvar layout' : 'Renomear layout'}
          nomeInicial={dialogo === 'renomear' ? (escolhido?.nome ?? '') : ''}
          salvando={gravacao.isPending}
          erro={erro}
          onSalvar={(nome) => gravacao.mutate({ tipo: dialogo, nome })}
          onFechar={() => abrir(null)}
        />
      )}
      {dialogo === 'excluir' && escolhido && (
        <Dialog
          open
          onClose={exclusao.isPending ? undefined : () => abrir(null)}
          fullWidth
          maxWidth="xs"
          aria-labelledby="titulo-excluir-layout"
        >
          <DialogTitle id="titulo-excluir-layout" sx={{ overflowWrap: 'anywhere' }}>
            Excluir o layout {escolhido.nome}?
          </DialogTitle>
          <DialogContent>
            {erro && (
              <Alert severity="error" sx={{ mb: 2 }}>
                {erro}
              </Alert>
            )}
            <DialogContentText>
              Ele sai da sua lista e não pode ser recuperado. Os PDFs já gerados não mudam.
            </DialogContentText>
          </DialogContent>
          <DialogActions sx={{ px: 3, pb: 2 }}>
            <Button onClick={() => abrir(null)} disabled={exclusao.isPending}>
              Cancelar
            </Button>
            <Button
              color="error"
              variant="contained"
              onClick={() => exclusao.mutate(escolhido)}
              disabled={exclusao.isPending}
            >
              {exclusao.isPending ? 'Excluindo…' : 'Excluir layout'}
            </Button>
          </DialogActions>
        </Dialog>
      )}
    </Stack>
  )
}
