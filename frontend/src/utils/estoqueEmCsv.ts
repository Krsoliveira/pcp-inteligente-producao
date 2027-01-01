import { TIPO_MATERIAL_LABEL, type PosicaoEstoque } from '../types'
import { colunasEmCsv, type ColunaDeExportacao } from './colunasDeExportacao'
import { formatarCodigoMaterial, formatarData, formatarDataHora } from './formatacao'

/** Sem a vírgula entre a data e a hora, que faria o Excel ler o valor como texto. */
const dataEHora = (instante: string) => formatarDataHora(instante).replace(',', '')

/** A unidade fica numa coluna própria para os números poderem ser somados. */
export const COLUNAS_DO_ESTOQUE: ColunaDeExportacao<PosicaoEstoque>[] = [
  { chave: 'codigo', rotulo: 'Código', valor: (p) => formatarCodigoMaterial(p.codigo) },
  { chave: 'descricao', rotulo: 'Descrição', valor: (p) => p.descricao },
  { chave: 'tipo', rotulo: 'Tipo', valor: (p) => TIPO_MATERIAL_LABEL[p.tipo] },
  { chave: 'unidade', rotulo: 'Unidade', valor: (p) => p.unidadeDeMedida },
  { chave: 'disponivel', rotulo: 'Disponível', valor: (p) => p.saldoDisponivel, numerica: true },
  { chave: 'minimo', rotulo: 'Mínimo', valor: (p) => p.estoqueMinimo, numerica: true },
  { chave: 'lotes', rotulo: 'Lotes', valor: (p) => p.lotesDisponiveis, numerica: true },
  { chave: 'indisponivel', rotulo: 'Indisponível', valor: (p) => p.saldoIndisponivel, numerica: true },
  {
    chave: 'proximoVencimento',
    rotulo: 'Próximo vencimento',
    valor: (p) => p.proximoVencimento && formatarData(p.proximoVencimento),
  },
  { chave: 'ultimaEntrada', rotulo: 'Última entrada', valor: (p) => p.ultimaEntrada && dataEHora(p.ultimaEntrada) },
]

export const estoqueEmCsv = (posicoes: PosicaoEstoque[]): string => colunasEmCsv(COLUNAS_DO_ESTOQUE, posicoes)
