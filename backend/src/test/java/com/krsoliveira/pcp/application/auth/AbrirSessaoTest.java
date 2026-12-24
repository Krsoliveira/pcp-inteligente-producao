package com.krsoliveira.pcp.application.auth;

import com.krsoliveira.pcp.domain.usuario.Usuario;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AbrirSessaoTest {

    private static final String EMAIL = "ana@teste.local";

    private final UsuarioRepositoryEmMemoria usuarios = new UsuarioRepositoryEmMemoria();
    private final AbrirSessao abrirSessao = new AbrirSessao(usuarios);

    @Test
    @DisplayName("cada login abre uma sessão diferente, e a gravada é a mais recente")
    void cadaLoginTrocaASessao() {
        usuarios.salvar(Usuario.criar("Ana", EMAIL, "hash", UUID.randomUUID()));

        UUID primeira = abrirSessao.executar(EMAIL);
        UUID segunda = abrirSessao.executar(EMAIL);

        assertThat(segunda).isNotEqualTo(primeira);
        assertThat(usuarios.sessaoDe(EMAIL)).isEqualTo(segunda);
    }

    @Test
    @DisplayName("se a sessão não foi gravada, falha: nenhum token é entregue")
    void semGravarNaoHaSessao() {
        assertThatThrownBy(() -> abrirSessao.executar("ninguem@teste.local")).isInstanceOf(IllegalStateException.class);
    }
}
