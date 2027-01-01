import { useState, type FormEvent } from 'react'
import Alert from '@mui/material/Alert'
import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import Dialog from '@mui/material/Dialog'
import DialogActions from '@mui/material/DialogActions'
import DialogContent from '@mui/material/DialogContent'
import DialogTitle from '@mui/material/DialogTitle'
import Stack from '@mui/material/Stack'
import TextField from '@mui/material/TextField'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { buscarFornecedor, cadastrarFornecedor, editarFornecedor, invalidarFornecedores } from '../../api/fornecedores'
import type { Fornecedor } from '../../types'
import { cnpjSemPontuacao, formatarCnpj, temFormatoDeCnpj } from '../../utils/cnpj'
import { ehEdicaoConcorrente, errosPorCampo, mensagemDeErroDaApi } from '../../utils/mensagensDeErro'

const TAMANHO_MAXIMO_DO_NOME = 150

/** O que já vem preenchido num cadastro novo. */
export type DadosIniciais = Partial<Pick<Fornecedor, 'nome' | 'cnpj'>>

interface FornecedorDialogProps {
  /** Fornecedor a editar; sem ele, cadastra um novo. */
  fornecedor?: Fornecedor
  inicial?: DadosIniciais
  onSalvo?: (salvo: Fornecedor) => void
  onFechar: () => void
}

const camposDe = (dados?: DadosIniciais) => ({ nome: dados?.nome ?? '', cnpj: formatarCnpj(dados?.cnpj ?? '') })

/**
 * Cadastra ou edita um fornecedor. Monte só enquanto estiver aberto: guarda o fornecedor como estava ao abrir, e o servidor
 * recusa (409) se outra pessoa o alterou depois (ADR-0034).
 */
export function FornecedorDialog({ fornecedor, inicial, onSalvo, onFechar }: FornecedorDialogProps) {
  const [lido, setLido] = useState(fornecedor)
  const [campos, setCampos] = useState(() => camposDe(fornecedor ?? inicial))
  const [recusados, setRecusados] = useState<Partial<typeof campos>>({})
  const [erro, setErro] = useState<string | null>(null)
  const [conflito, setConflito] = useState(false)
  const queryClient = useQueryClient()

  const nome = campos.nome.trim()
  const cnpj = cnpjSemPontuacao(campos.cnpj)
  const mudouONome = lido !== undefined && nome !== '' && nome !== lido.nome
  const mudou = lido === undefined || mudouONome || cnpj !== (lido.cnpj ?? '')

  const { mutate: salvar, isPending: salvando } = useMutation({
    mutationFn: () =>
      lido
        ? editarFornecedor(lido.id, { nome, cnpj: cnpj || null, versao: lido.versao })
        : cadastrarFornecedor({ nome, cnpj: cnpj || null }),
    onSuccess: (salvo) => {
      onSalvo?.(salvo)
      onFechar()
    },
    onError: (err: unknown) => {
      const { nome: erroNoNome, cnpj: erroNoCnpj } = errosPorCampo(err)
      if (erroNoNome || erroNoCnpj) {
        setRecusados({ nome: erroNoNome, cnpj: erroNoCnpj })
        return
      }
      setConflito(ehEdicaoConcorrente(err))
      setErro(mensagemDeErroDaApi(err, 'Não foi possível salvar o fornecedor. Tente novamente.'))
    },
    // Na recusa também: ela costuma vir de mudança feita por outra pessoa.
    onSettled: () => {
      invalidarFornecedores(queryClient)
    },
  })

  /** Troca o formulário pelo fornecedor como está agora no servidor. */
  const { mutate: carregarVersaoAtual, isPending: recarregando } = useMutation({
    mutationFn: (id: string) => buscarFornecedor(id),
    onSuccess: (atual) => {
      setLido(atual)
      setCampos(camposDe(atual))
      setRecusados({})
      setErro(null)
      setConflito(false)
    },
    onError: (err: unknown) => {
      setErro(mensagemDeErroDaApi(err, 'Não foi possível carregar a versão atual do fornecedor. Tente novamente.'))
    },
  })

  const alterar = (campo: keyof typeof campos, valor: string) => {
    // O aviso de conflito fica até recarregar: sem isso, digitar esconderia a única saída.
    if (!conflito) setErro(null)
    setRecusados((atuais) => ({ ...atuais, [campo]: undefined }))
    setCampos((atuais) => ({ ...atuais, [campo]: valor }))
  }

  const enviar = (evento: FormEvent) => {
    evento.preventDefault()
    if (salvando || recarregando || conflito) return
    const novosRecusados = {
      nome: nome ? undefined : 'Informe o nome do fornecedor.',
      cnpj:
        !cnpj || temFormatoDeCnpj(cnpj)
          ? undefined
          : 'O CNPJ tem 14 caracteres, e os dois últimos são números. Confira o que foi digitado.',
    }
    setRecusados(novosRecusados)
    if (novosRecusados.nome || novosRecusados.cnpj) return
    // Sem mudança não há o que salvar: enviar deixaria um "Alterado" vazio no histórico.
    if (!mudou) {
      onFechar()
      return
    }
    salvar()
  }

  return (
    <Dialog open onClose={salvando ? undefined : onFechar} fullWidth maxWidth="xs" aria-labelledby="titulo-fornecedor">
      <DialogTitle id="titulo-fornecedor">{fornecedor ? 'Editar fornecedor' : 'Novo fornecedor'}</DialogTitle>
      <Box component="form" onSubmit={enviar} noValidate sx={{ display: 'contents' }}>
        <DialogContent dividers>
          <Stack spacing={2}>
            {erro && (
              // O botão desce para a linha de baixo, em vez de espremer a mensagem.
              <Alert
                severity={conflito ? 'warning' : 'error'}
                sx={{ flexWrap: 'wrap', '& .MuiAlert-message': { flex: '1 1 240px' } }}
                action={
                  conflito && lido ? (
                    <Button
                      color="inherit"
                      size="small"
                      sx={{ whiteSpace: 'nowrap' }}
                      onClick={() => carregarVersaoAtual(lido.id)}
                      disabled={recarregando}
                    >
                      {recarregando ? 'Carregando…' : 'Carregar versão atual'}
                    </Button>
                  ) : undefined
                }
              >
                {erro}
              </Alert>
            )}
            <TextField
              label="Nome *"
              value={campos.nome}
              onChange={(e) => alterar('nome', e.target.value)}
              fullWidth
              autoFocus
              placeholder="Ex.: Aços Brasil Ltda"
              error={Boolean(recusados.nome)}
              helperText={recusados.nome ?? 'O nome da empresa, como sai na nota fiscal.'}
              slotProps={{ htmlInput: { maxLength: TAMANHO_MAXIMO_DO_NOME, 'aria-required': true } }}
            />
            {mudouONome && (
              <Alert severity="info">
                O nome novo aparece em todas as notas e lotes deste fornecedor, inclusive os antigos. O nome anterior
                fica no histórico.
              </Alert>
            )}
            <TextField
              label="CNPJ"
              value={campos.cnpj}
              onChange={(e) => alterar('cnpj', e.target.value)}
              fullWidth
              placeholder="Ex.: 12.ABC.345/01DE-35"
              error={Boolean(recusados.cnpj)}
              helperText={recusados.cnpj ?? 'Opcional. Com números ou letras, com ou sem pontuação.'}
              slotProps={{ htmlInput: { autoComplete: 'off', autoCapitalize: 'characters', spellCheck: false } }}
            />
          </Stack>
        </DialogContent>
        <DialogActions sx={{ px: 3, py: 2 }}>
          <Button onClick={onFechar} disabled={salvando}>
            Cancelar
          </Button>
          <Button type="submit" variant="contained" disabled={salvando || recarregando || conflito}>
            {salvando ? 'Salvando…' : fornecedor ? 'Salvar' : 'Cadastrar'}
          </Button>
        </DialogActions>
      </Box>
    </Dialog>
  )
}
