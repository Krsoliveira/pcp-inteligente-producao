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
import CentroIcon from '@mui/icons-material/PrecisionManufacturingOutlined'
import SearchIcon from '@mui/icons-material/Search'
import { pesquisarCentros } from '../api/centrosDeTrabalho'
import { CentroDialog } from '../components/centros/CentroDialog'
import { CentrosTable, colunasDeCentros, type AcaoDoCentro } from '../components/centros/CentrosTable'
import { SituacaoDoCentroDialog } from '../components/centros/SituacaoDoCentroDialog'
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
import type { CentroDeTrabalho } from '../types'
import { contagem } from '../utils/formatacao'
import { mensagemDeErroAoCarregar } from '../utils/mensagensDeErro'

/** Situação na URL → filtro da API; qualquer outro valor mostra todas. */
const ATIVO_POR_SITUACAO = new Map([
  ['ATIVO', true],
  ['INATIVO', false],
])

/** Aberto agora: o cadastro, ou uma ação sobre um centro. */
type Aberto = { acao: 'cadastrar' } | { acao: AcaoDoCentro; centro: CentroDeTrabalho }

/** Postos e linhas que executam as ordens (ADR-0043): consulta, cadastro, edição, situação e histórico. */
export function CentrosDeTrabalhoPage() {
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
    itens: centros,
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
    chave: ['centros-de-trabalho', buscaAplicada, situacaoAplicada],
    consultar: (pedido) => pesquisarCentros({ busca: buscaAplicada || undefined, ativo, ...pedido }),
  })
  const tabela = useTabelaInterativa(centros, colunasDeCentros)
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
      ? contagem(total, 'centro encontrado', 'centros encontrados')
      : contagem(total, 'centro cadastrado', 'centros cadastrados')
  }

  return (
    <Box>
      <PageHeader
        titulo="Centros de trabalho"
        subtitulo={subtitulo()}
        breadcrumbs={[{ label: 'Cadastros' }, { label: 'Centros de trabalho' }]}
        action={
          <SePermitido qualquer={['CENTRO_CADASTRAR']}>
            <Button variant="contained" startIcon={<AddIcon />} onClick={() => setAberto({ acao: 'cadastrar' })}>
              Novo centro
            </Button>
          </SePermitido>
        }
      />

      <PainelDeConsulta onPesquisar={pesquisar} onLimpar={limpar}>
        <TextField
          label="Nome"
          placeholder="Ex.: montagem"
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
          {mensagemDeErroAoCarregar(error, 'Não foi possível carregar os centros de trabalho.')}
        </Alert>
      )}

      {!falhouSemDados && (
        <Card>
          {isLoading ? (
            <Skeleton variant="rounded" height={320} sx={{ m: 2 }} />
          ) : centros.length === 0 && filtrando ? (
            <EmptyState
              Icone={CentroIcon}
              titulo="Nenhum centro encontrado com os filtros"
              descricao="Tente ajustar os filtros de busca."
              acaoLabel="Limpar filtros"
              onAcao={limpar}
            />
          ) : centros.length === 0 ? (
            <EmptyState
              Icone={CentroIcon}
              titulo="Nenhum centro de trabalho cadastrado"
              descricao="Cadastre os postos e as linhas que executam as ordens. Toda ordem precisa de um centro ativo."
              acaoLabel={tem('CENTRO_CADASTRAR') ? 'Cadastrar primeiro centro' : undefined}
              onAcao={() => setAberto({ acao: 'cadastrar' })}
            />
          ) : (
            <Box sx={{ opacity: isPlaceholderData ? 0.6 : 1, transition: 'opacity 150ms' }}>
              <ResumoDaTabela
                exibidas={tabela.linhas.length}
                naPagina={centros.length}
                filtrando={tabela.controle.filtrando}
                onLimpar={tabela.controle.limparFiltros}
              />
              <CentrosTable
                centros={tabela.linhas}
                controle={tabela.controle}
                onAcao={(acao, centro) => setAberto({ acao, centro })}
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

      {aberto?.acao === 'cadastrar' && <CentroDialog onFechar={fechar} />}
      {aberto?.acao === 'editar' && <CentroDialog centro={aberto.centro} onFechar={fechar} />}
      {aberto?.acao === 'situacao' && <SituacaoDoCentroDialog centro={aberto.centro} onFechar={fechar} />}
      {aberto?.acao === 'historico' && (
        <Dialog open onClose={fechar} fullWidth maxWidth="sm" aria-labelledby="titulo-historico-centro">
          <DialogTitle id="titulo-historico-centro" sx={{ overflowWrap: 'anywhere' }}>
            Centro {aberto.centro.nome}
          </DialogTitle>
          <DialogContent>
            <HistoricoAuditoria tipoEntidade="CENTRO_DE_TRABALHO" entidadeId={aberto.centro.id} />
          </DialogContent>
          <DialogActions sx={{ px: 3, pb: 2 }}>
            <Button onClick={fechar}>Fechar</Button>
          </DialogActions>
        </Dialog>
      )}
    </Box>
  )
}
