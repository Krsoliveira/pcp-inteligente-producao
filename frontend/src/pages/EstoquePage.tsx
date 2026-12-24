import { useState } from 'react'
import { Link as RouterLink, useNavigate } from 'react-router-dom'
import Alert from '@mui/material/Alert'
import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import Skeleton from '@mui/material/Skeleton'
import WarehouseIcon from '@mui/icons-material/WarehouseOutlined'
import { useQuery } from '@tanstack/react-query'
import { pesquisarEstoque } from '../api/estoque'
import { LerQr } from '../components/lotes/LerQr'
import { AlertaDeEstoque } from '../components/suprimentos/AlertaDeEstoque'
import { CamposFiltroEstoque } from '../components/suprimentos/CamposFiltroEstoque'
import { ResumoDaTabela, useTabelaInterativa } from '../components/consulta/TabelaInterativa'
import { EstoqueTable, colunasDeEstoque } from '../components/suprimentos/EstoqueTable'
import { PainelDeConsulta } from '../components/consulta/PainelDeConsulta'
import { CartaoDeRecentes } from '../components/consulta/CartaoDeRecentes'
import { PageHeader } from '../components/PageHeader'
import { EmptyState } from '../components/EmptyState'
import { mensagemDeErroAoCarregar } from '../utils/mensagensDeErro'
import { montarBusca } from '../utils/url'
import type { TipoMaterial } from '../types'

/** Estoque, primeira etapa: escolher o que consultar (ou abrir um dos 10 materiais com entrada mais recente). */
export function EstoquePage() {
  const navigate = useNavigate()
  const [busca, setBusca] = useState('')
  const [tipo, setTipo] = useState<TipoMaterial | 'TODOS'>('TODOS')
  const [somenteComSaldo, setSomenteComSaldo] = useState(false)
  const [abaixoDoMinimo, setAbaixoDoMinimo] = useState(false)

  const recentes = useQuery({
    queryKey: ['estoque', 'recentes', 10],
    queryFn: () => pesquisarEstoque({ pagina: 0, tamanho: 10 }),
  })

  const itensRecentes = recentes.data?.itens ?? []
  const tabela = useTabelaInterativa(itensRecentes, colunasDeEstoque)

  const verResultados = (filtros: Record<string, string | undefined> = {}) =>
    navigate({ pathname: '/estoque/resultados', search: montarBusca(filtros) })
  const aplicar = ({ comSaldo = somenteComSaldo, abaixo = abaixoDoMinimo } = {}) =>
    verResultados({
      busca: busca.trim(),
      tipo: tipo === 'TODOS' ? undefined : tipo,
      somenteComSaldo: comSaldo ? 'true' : undefined,
      abaixoDoMinimo: abaixo ? 'true' : undefined,
    })
  const pesquisar = () => aplicar()
  // Os interruptores aplicam na hora, com o que já estiver digitado: não há o que "pesquisar" depois de ligá-los.
  const alternarSaldo = (comSaldo: boolean) => {
    setSomenteComSaldo(comSaldo)
    aplicar({ comSaldo })
  }
  const alternarMinimo = (abaixo: boolean) => {
    setAbaixoDoMinimo(abaixo)
    aplicar({ abaixo })
  }
  const limpar = () => {
    setBusca('')
    setTipo('TODOS')
    setSomenteComSaldo(false)
    setAbaixoDoMinimo(false)
  }

  return (
    <Box>
      <PageHeader
        titulo="Estoque"
        subtitulo="Pesquise por código, descrição ou tipo, ou veja as últimas entradas · saldo calculado a partir dos lotes"
        breadcrumbs={[{ label: 'Suprimentos' }, { label: 'Estoque' }]}
        action={
          <Box sx={{ display: 'flex', gap: 1, flexWrap: 'wrap' }}>
            <LerQr />
            <Button component={RouterLink} to="/lotes/resultados" variant="outlined">
              Ver lotes
            </Button>
          </Box>
        }
      />

      <AlertaDeEstoque />

      <PainelDeConsulta onPesquisar={pesquisar} onLimpar={limpar}>
        <CamposFiltroEstoque
          busca={busca}
          onBusca={setBusca}
          tipo={tipo}
          onTipo={setTipo}
          somenteComSaldo={somenteComSaldo}
          onSomenteComSaldo={alternarSaldo}
          abaixoDoMinimo={abaixoDoMinimo}
          onAbaixoDoMinimo={alternarMinimo}
        />
      </PainelDeConsulta>

      <CartaoDeRecentes titulo="10 materiais com entrada mais recente" onVerTodas={() => verResultados()}>
        {recentes.isLoading ? (
          <Skeleton variant="rounded" height={320} sx={{ m: 2 }} />
        ) : recentes.isError ? (
          <Alert severity="error" sx={{ m: 2 }}>
            {mensagemDeErroAoCarregar(recentes.error, 'Não foi possível carregar o estoque.')}
          </Alert>
        ) : (recentes.data?.itens.length ?? 0) === 0 ? (
          <EmptyState
            Icone={WarehouseIcon}
            titulo="Nenhum material cadastrado"
            descricao="O estoque nasce das entradas de notas fiscais e das ordens de produção concluídas."
          />
        ) : (
          <>
            <ResumoDaTabela
              exibidas={tabela.linhas.length}
              naPagina={itensRecentes.length}
              filtrando={tabela.controle.filtrando}
              onLimpar={tabela.controle.limparFiltros}
            />
            <EstoqueTable posicoes={tabela.linhas} controle={tabela.controle} />
          </>
        )}
      </CartaoDeRecentes>
    </Box>
  )
}
