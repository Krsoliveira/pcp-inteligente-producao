const PONTUACAO = /[\s./-]/g
const FORMATO = /^[0-9A-Z]{12}\d{2}$/

/** O CNPJ digitado na forma em que o servidor o guarda: 14 caracteres, em maiúsculas e sem pontuação. */
export const cnpjSemPontuacao = (texto: string) => texto.replace(PONTUACAO, '').toUpperCase()

/** Só o formato, numérico ou alfanumérico. Os dígitos verificadores são conferidos pelo servidor. */
export const temFormatoDeCnpj = (cnpj: string) => FORMATO.test(cnpj)

/** "12ABC34501DE35" vira "12.ABC.345/01DE-35"; o que não tem 14 caracteres volta como veio. */
export const formatarCnpj = (cnpj: string) =>
  cnpj.replace(/^(\w{2})(\w{3})(\w{3})(\w{4})(\w{2})$/, '$1.$2.$3/$4-$5')
