import { TIPO_MATERIAL_LABEL, type PosicaoEstoque } from '../types'
import { montarCsv } from './csv'
import { formatarCodigoMaterial, formatarData, formatarDataHora } from './formatacao'

const CABECALHO = [
  'Código', 'Descrição', 'Tipo', 'Unidade', 'Disponível', 'Lotes', 'Indisponível', 'Próximo vencimento', 'Última entrada',
]

/** Sem a vírgula entre a data e a hora, que faria o Excel ler o valor como texto. */
const dataEHora = (instante: string) => formatarDataHora(instante).replace(',', '')

/** A posição de estoque em CSV, com a unidade numa coluna própria para os números poderem ser somados. */
export const estoqueEmCsv = (posicoes: PosicaoEstoque[]): string =>
  montarCsv(CABECALHO, posicoes.map((p) => [
    formatarCodigoMaterial(p.codigo), p.descricao, TIPO_MATERIAL_LABEL[p.tipo], p.unidadeDeMedida,
    p.saldoDisponivel, p.lotesDisponiveis, p.saldoIndisponivel,
    p.proximoVencimento && formatarData(p.proximoVencimento), p.ultimaEntrada && dataEHora(p.ultimaEntrada),
  ]))
