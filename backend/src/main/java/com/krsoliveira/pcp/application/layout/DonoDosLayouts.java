package com.krsoliveira.pcp.application.layout;

import com.krsoliveira.pcp.application.comum.PermissoesDoUsuarioAtual;
import com.krsoliveira.pcp.application.comum.UsuarioAtual;
import com.krsoliveira.pcp.domain.acesso.AcessoNegadoException;
import com.krsoliveira.pcp.domain.layout.RelatorioExportavel;
import com.krsoliveira.pcp.domain.usuario.Usuario;
import com.krsoliveira.pcp.domain.usuario.UsuarioRepository;
import java.util.UUID;

/** Quem está logado: o dono dos layouts vem sempre daqui, nunca da requisição. */
public class DonoDosLayouts {

    private final UsuarioAtual usuarioAtual;
    private final UsuarioRepository usuarios;
    private final PermissoesDoUsuarioAtual permissoes;

    public DonoDosLayouts(UsuarioAtual usuarioAtual, UsuarioRepository usuarios, PermissoesDoUsuarioAtual permissoes) {
        this.usuarioAtual = usuarioAtual;
        this.usuarios = usuarios;
        this.permissoes = permissoes;
    }

    UUID id() {
        return usuarios.porEmail(usuarioAtual.identificador())
                .map(Usuario::getId)
                .orElseThrow(() -> new IllegalStateException("Usuário autenticado não encontrado."));
    }

    /**
     * Até o fim da transação, outra gravação da mesma pessoa espera: dois envios simultâneos não furam o limite, não
     * repetem o nome nem se sobrepõem.
     */
    UUID idParaGravar() {
        UUID id = id();
        usuarios.porIdParaAtualizar(id);
        return id;
    }

    void exigirAcessoAo(RelatorioExportavel relatorio) {
        if (!permissoes.permissoes().contains(relatorio.permissao())) {
            throw new AcessoNegadoException("Você não tem permissão para fazer isso.");
        }
    }
}
