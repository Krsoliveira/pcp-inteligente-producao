const SESSAO_SUBSTITUIDA = 'sessao-substituida'

/** Endereço do login para quem perdeu a sessão porque a mesma conta entrou em outro lugar. */
export const LOGIN_COM_SESSAO_SUBSTITUIDA = `/login?motivo=${SESSAO_SUBSTITUIDA}`

/** Explicação do motivo que veio no endereço, ou `null`. O texto é fixo: nada do endereço aparece na tela. */
export function explicacaoDoLogin(busca: string): string | null {
  return new URLSearchParams(busca).get('motivo') === SESSAO_SUBSTITUIDA
    ? 'Sua conta foi acessada em outro lugar, e esta sessão foi encerrada. Se não foi você, entre e troque a senha.'
    : null
}
