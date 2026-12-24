package com.krsoliveira.pcp.application.auth;

import com.krsoliveira.pcp.domain.usuario.UsuarioRepository;

import java.util.UUID;

/**
 * Caso de uso: abrir a sessão de quem acabou de se autenticar. Cada conta tem uma sessão por vez, então a anterior deixa
 * de valer (ADR-0046). Se a gravação falhar, o login falha junto: um token sem sessão gravada nasceria recusado.
 */
public class AbrirSessao {

    private final UsuarioRepository usuarioRepository;

    public AbrirSessao(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    /** Devolve o identificador da sessão nova, que vai dentro do token. */
    public UUID executar(String email) {
        UUID sessao = UUID.randomUUID();
        if (!usuarioRepository.registrarSessao(email, sessao)) {
            throw new IllegalStateException("Usuário autenticado não encontrado ao abrir a sessão.");
        }
        return sessao;
    }
}
