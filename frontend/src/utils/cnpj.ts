/** "12ABC34501DE35" vira "12.ABC.345/01DE-35"; o que não tem 14 caracteres volta como veio. */
export const formatarCnpj = (cnpj: string) =>
  cnpj.replace(/^(\w{2})(\w{3})(\w{3})(\w{4})(\w{2})$/, '$1.$2.$3/$4-$5')
