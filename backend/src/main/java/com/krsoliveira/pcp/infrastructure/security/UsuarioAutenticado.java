package com.krsoliveira.pcp.infrastructure.security;

import java.time.Instant;
import java.util.Collection;
import java.util.UUID;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.User;

/** O usuário carregado para o Spring Security, com o que é preciso para conferir se um token ainda vale. */
class UsuarioAutenticado extends User {

    private final transient Instant senhaAlteradaEm;
    private final transient UUID sessaoAtual;

    UsuarioAutenticado(
            String email,
            String senhaHash,
            boolean ativo,
            Collection<? extends GrantedAuthority> autoridades,
            Instant senhaAlteradaEm,
            UUID sessaoAtual) {
        super(email, senhaHash, ativo, true, true, true, autoridades);
        this.senhaAlteradaEm = senhaAlteradaEm;
        this.sessaoAtual = sessaoAtual;
    }

    /** Nula: a conta ainda não entrou desde que existe sessão única. */
    UUID getSessaoAtual() {
        return sessaoAtual;
    }

    /** Nulo: a senha não mudou desde que esta informação passou a ser guardada. */
    Instant getSenhaAlteradaEm() {
        return senhaAlteradaEm;
    }
}
