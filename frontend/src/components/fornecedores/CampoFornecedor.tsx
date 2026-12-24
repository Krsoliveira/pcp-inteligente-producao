import { useState } from 'react'
import Autocomplete from '@mui/material/Autocomplete'
import ListItemText from '@mui/material/ListItemText'
import TextField from '@mui/material/TextField'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { pesquisarFornecedores } from '../../api/fornecedores'
import { usePermissoes } from '../../hooks/usePermissoes'
import { useValorAssentado } from '../../hooks/useValorAssentado'
import { cnpjSemPontuacao, formatarCnpj, temFormatoDeCnpj } from '../../utils/cnpj'
import { FornecedorDialog, type DadosIniciais } from './FornecedorDialog'

const SUGESTOES = 20

interface Opcao {
  nome: string
  cnpj?: string | null
  /** A última opção da lista: abre o cadastro em vez de escolher. */
  cadastrar?: boolean
}

interface CampoFornecedorProps {
  /** Nome do fornecedor escolhido; vazio enquanto não há escolha. */
  valor: string
  onChange: (nome: string) => void
  erro?: string
}

/** Quem procurou pelo CNPJ e não achou já o encontra preenchido no cadastro. */
const dadosDaBusca = (texto: string): DadosIniciais =>
  temFormatoDeCnpj(cnpjSemPontuacao(texto)) ? { cnpj: cnpjSemPontuacao(texto) } : { nome: texto }

const textoDaOpcao = (opcao: Opcao) => {
  if (!opcao.cadastrar) return opcao.nome
  return opcao.nome ? `Cadastrar “${opcao.nome}”` : 'Cadastrar novo fornecedor'
}

/**
 * Escolha do fornecedor entre os ativos do cadastro, buscando no servidor por nome ou CNPJ. Quem pode cadastrar faz isso
 * dali mesmo, sem perder a nota já preenchida (CA-13).
 */
export function CampoFornecedor({ valor, onChange, erro }: CampoFornecedorProps) {
  const { tem } = usePermissoes()
  const podeCadastrar = tem('FORNECEDOR_CADASTRAR')
  const [texto, setTexto] = useState(valor)
  const [cadastro, setCadastro] = useState<DadosIniciais | null>(null)

  // Com um fornecedor já escolhido, abrir a lista mostra todos, e não só ele.
  const digitado = texto === valor ? '' : texto.trim()
  const busca = useValorAssentado(digitado)
  const { data, isError, isFetching } = useQuery({
    queryKey: ['fornecedores', 'ativos', busca],
    queryFn: () => pesquisarFornecedores({ busca: busca || undefined, ativo: true, pagina: 0, tamanho: SUGESTOES }),
    placeholderData: keepPreviousData,
  })
  const buscando = isFetching || busca !== digitado
  const encontrados: Opcao[] = data?.itens ?? []
  const jaExiste = encontrados.some((f) => f.nome.toLowerCase() === digitado.toLowerCase())
  const ofereceCadastro = podeCadastrar && !buscando && !isError && !jaExiste
  const opcoes: Opcao[] = ofereceCadastro ? [...encontrados, { nome: digitado, cadastrar: true }] : encontrados

  const ajuda = () => {
    if (isError) return 'Não foi possível carregar os fornecedores. Feche e abra esta janela para tentar de novo.'
    if (erro) return erro
    if (!podeCadastrar) return 'Não está na lista? Peça o cadastro a quem cuida dos fornecedores.'
    return 'Procure pelo nome ou CNPJ. Se não existir, cadastre pela própria lista.'
  }

  const escolher = (opcao: Opcao | null) => {
    if (opcao?.cadastrar) setCadastro(dadosDaBusca(opcao.nome))
    else onChange(opcao?.nome ?? '')
  }

  return (
    <>
      <Autocomplete<Opcao>
        options={opcoes}
        value={valor ? { nome: valor } : null}
        onChange={(_, opcao) => escolher(opcao)}
        inputValue={texto}
        onInputChange={(_, novo) => setTexto(novo)}
        // O servidor já filtrou; filtrar de novo aqui esconderia o que foi achado pelo CNPJ.
        filterOptions={(todas) => todas}
        getOptionLabel={(opcao) => opcao.nome}
        getOptionKey={(opcao) => (opcao.cadastrar ? 'cadastrar' : opcao.nome)}
        isOptionEqualToValue={(opcao, escolhida) => !opcao.cadastrar && opcao.nome === escolhida.nome}
        loading={buscando}
        loadingText="Procurando fornecedores…"
        noOptionsText={isError ? 'Não foi possível carregar os fornecedores.' : 'Nenhum fornecedor ativo encontrado.'}
        renderOption={({ key, ...props }, opcao) => (
          <li key={key} {...props}>
            <ListItemText
              primary={textoDaOpcao(opcao)}
              secondary={opcao.cnpj ? formatarCnpj(opcao.cnpj) : undefined}
              slotProps={{
                primary: {
                  variant: 'body2',
                  sx: { overflowWrap: 'anywhere', ...(opcao.cadastrar && { color: 'primary.main', fontWeight: 600 }) },
                },
              }}
            />
          </li>
        )}
        renderInput={(parametros) => (
          <TextField
            {...parametros}
            label="Fornecedor *"
            error={isError || Boolean(erro)}
            helperText={ajuda()}
            slotProps={{
              ...parametros.slotProps,
              htmlInput: { ...parametros.slotProps.htmlInput, maxLength: 150, 'aria-required': true },
            }}
          />
        )}
      />
      {cadastro && (
        <FornecedorDialog inicial={cadastro} onSalvo={(f) => onChange(f.nome)} onFechar={() => setCadastro(null)} />
      )}
    </>
  )
}
