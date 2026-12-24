import { useState } from 'react'
import Alert from '@mui/material/Alert'
import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import Card from '@mui/material/Card'
import Dialog from '@mui/material/Dialog'
import DialogActions from '@mui/material/DialogActions'
import DialogContent from '@mui/material/DialogContent'
import DialogTitle from '@mui/material/DialogTitle'
import InputAdornment from '@mui/material/InputAdornment'
import MenuItem from '@mui/material/MenuItem'
import Skeleton from '@mui/material/Skeleton'
import TextField from '@mui/material/TextField'
import AddIcon from '@mui/icons-material/Add'
import FornecedorIcon from '@mui/icons-material/LocalShippingOutlined'
import SearchIcon from '@mui/icons-material/Search'
import { pesquisarFornecedores } from '../api/fornecedores'
import { FornecedorDialog } from '../components/fornecedores/FornecedorDialog'
import {
  FornecedoresTable,
  colunasDeFornecedores,
  type AcaoDoFornecedor,
} from '../components/fornecedores/FornecedoresTable'
import { SituacaoDoFornecedorDialog } from '../components/fornecedores/SituacaoDoFornecedorDialog'
import { PainelDeConsulta } from '../components/consulta/PainelDeConsulta'
import { ResumoDaTabela, useTabelaInterativa } from '../components/consulta/TabelaInterativa'
import { EmptyState } from '../components/EmptyState'
import { HistoricoAuditoria } from '../components/HistoricoAuditoria'
import { PageHeader } from '../components/PageHeader'
import { PaginacaoTabela } from '../components/PaginacaoTabela'
import { SePermitido } from '../components/SePermitido'
import { useParametrosDaUrl } from '../hooks/useParametrosDaUrl'
import { usePermissoes } from '../hooks/usePermissoes'
import { usePesquisaPaginada } from '../hooks/usePesquisaPaginada'
import { useSincronizarAoMudar } from '../hooks/useSincronizarAoMudar'
import type { Fornecedor } from '../types'
import { contagem } from '../utils/formatacao'
import { mensagemDeErroAoCarregar } from '../utils/mensagensDeErro'

/** Situação na URL → filtro da API; qualquer outro valor mostra todas. */
const ATIVO_POR_SITUACAO = new Map([
  ['ATIVO', true],
  ['INATIVO', false],
])

/** Aberto agora: o cadastro, ou uma ação sobre um fornecedor. */
type Aberto = { acao: 'cadastrar' } | { acao: AcaoDoFornecedor; fornecedor: Fornecedor }

/** Empresas de quem se compra material (ADR-0050): consulta, cadastro, edição, situação e histórico. */
export function FornecedoresPage() {
  const { tem } = usePermissoes()
  const url = useParametrosDaUrl()
  const buscaAplicada = url.texto('busca')
  const ativo = ATIVO_POR_SITUACAO.get(url.texto('situacao'))
  const situacaoAplicada = ativo === undefined ? 'TODAS' : url.texto('situacao')

  const [busca, setBusca] = useState(buscaAplicada)
  const [situacao, setSituacao] = useState(situacaoAplicada)
  useSincronizarAoMudar([buscaAplicada, situacaoAplicada], () => {
    setBusca(buscaAplicada)
    setSituacao(situacaoAplicada)
  })
  const [aberto, setAberto] = useState<Aberto | null>(null)
  const fechar = () => setAberto(null)

  const {
    itens: fornecedores,
    total,
    pagina,
    tamanho,
    isLoading,
    isError,
    error,
    isPlaceholderData,
    falhouSemDados,
  } = usePesquisaPaginada({
    url,
    chave: ['fornecedores', buscaAplicada, situacaoAplicada],
    consultar: (pedido) => pesquisarFornecedores({ busca: buscaAplicada || undefined, ativo, ...pedido }),
  })
  const tabela = useTabelaInterativa(fornecedores, colunasDeFornecedores)
  const filtrando = buscaAplicada !== '' || ativo !== undefined

  const pesquisar = () =>
    url.atualizar({ busca: busca.trim(), situacao: situacao === 'TODAS' ? undefined : situacao, pagina: undefined })
  const limpar = () => {
    setBusca('')
    setSituacao('TODAS')
    url.atualizar({ busca: undefined, situacao: undefined, pagina: undefined })
  }

  const subtitulo = () => {
    if (isLoading) return '…'
    if (falhouSemDados) return undefined
    return filtrando
      ? contagem(total, 'fornecedor encontrado', 'fornecedores encontrados')
      : contagem(total, 'fornecedor cadastrado', 'fornecedores cadastrados')
  }

  return (
    <Box>
      <PageHeader
        titulo="Fornecedores"
        subtitulo={subtitulo()}
        breadcrumbs={[{ label: 'Cadastros' }, { label: 'Fornecedores' }]}
        action={
          <SePermitido qualquer={['FORNECEDOR_CADASTRAR']}>
            <Button variant="contained" startIcon={<AddIcon />} onClick={() => setAberto({ acao: 'cadastrar' })}>
              Novo fornecedor
            </Button>
          </SePermitido>
        }
      />

      <PainelDeConsulta onPesquisar={pesquisar} onLimpar={limpar}>
        <TextField
          label="Nome ou CNPJ"
          placeholder="Ex.: aços brasil"
          value={busca}
          onChange={(e) => setBusca(e.target.value)}
          sx={{ flex: 1, minWidth: 200 }}
          slotProps={{
            input: {
              startAdornment: (
                <InputAdornment position="start">
                  <SearchIcon fontSize="small" color="action" />
                </InputAdornment>
              ),
            },
          }}
        />
        <TextField
          select
          label="Situação"
          value={situacao}
          onChange={(e) => setSituacao(e.target.value)}
          sx={{ minWidth: 160 }}
        >
          <MenuItem value="TODAS">Todas</MenuItem>
          <MenuItem value="ATIVO">Ativos</MenuItem>
          <MenuItem value="INATIVO">Inativos</MenuItem>
        </TextField>
      </PainelDeConsulta>

      {isError && (
        <Alert severity="error" sx={{ mb: 2 }}>
          {mensagemDeErroAoCarregar(error, 'Não foi possível carregar os fornecedores.')}
        </Alert>
      )}

      {!falhouSemDados && (
        <Card>
          {isLoading ? (
            <Skeleton variant="rounded" height={320} sx={{ m: 2 }} />
          ) : fornecedores.length === 0 && filtrando ? (
            <EmptyState
              Icone={FornecedorIcon}
              titulo="Nenhum fornecedor encontrado com os filtros"
              descricao="Tente ajustar os filtros de busca."
              acaoLabel="Limpar filtros"
              onAcao={limpar}
            />
          ) : fornecedores.length === 0 ? (
            <EmptyState
              Icone={FornecedorIcon}
              titulo="Nenhum fornecedor cadastrado"
              descricao="Cadastre as empresas de quem você compra material. Toda nota fiscal precisa de um fornecedor ativo."
              acaoLabel={tem('FORNECEDOR_CADASTRAR') ? 'Cadastrar primeiro fornecedor' : undefined}
              onAcao={() => setAberto({ acao: 'cadastrar' })}
            />
          ) : (
            <Box sx={{ opacity: isPlaceholderData ? 0.6 : 1, transition: 'opacity 150ms' }}>
              <ResumoDaTabela
                exibidas={tabela.linhas.length}
                naPagina={fornecedores.length}
                filtrando={tabela.controle.filtrando}
                onLimpar={tabela.controle.limparFiltros}
              />
              <FornecedoresTable
                fornecedores={tabela.linhas}
                controle={tabela.controle}
                onAcao={(acao, fornecedor) => setAberto({ acao, fornecedor })}
              />
              <PaginacaoTabela
                total={total}
                pagina={pagina}
                tamanho={tamanho}
                onPagina={(nova) => url.atualizar({ pagina: nova })}
                onTamanho={(novo) => url.atualizar({ tamanho: novo, pagina: undefined })}
              />
            </Box>
          )}
        </Card>
      )}

      {aberto?.acao === 'cadastrar' && <FornecedorDialog onFechar={fechar} />}
      {aberto?.acao === 'editar' && <FornecedorDialog fornecedor={aberto.fornecedor} onFechar={fechar} />}
      {aberto?.acao === 'situacao' && <SituacaoDoFornecedorDialog fornecedor={aberto.fornecedor} onFechar={fechar} />}
      {aberto?.acao === 'historico' && (
        <Dialog open onClose={fechar} fullWidth maxWidth="sm" aria-labelledby="titulo-historico-fornecedor">
          <DialogTitle id="titulo-historico-fornecedor" sx={{ overflowWrap: 'anywhere' }}>
            Fornecedor {aberto.fornecedor.nome}
          </DialogTitle>
          <DialogContent>
            <HistoricoAuditoria tipoEntidade="FORNECEDOR" entidadeId={aberto.fornecedor.id} />
          </DialogContent>
          <DialogActions sx={{ px: 3, pb: 2 }}>
            <Button onClick={fechar}>Fechar</Button>
          </DialogActions>
        </Dialog>
      )}
    </Box>
  )
}
