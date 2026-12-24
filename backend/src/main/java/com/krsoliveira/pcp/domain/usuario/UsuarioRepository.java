package com.krsoliveira.pcp.domain.usuario;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Porta do domínio para persistência de usuários.
 * A implementação concreta usa JPA/PostgreSQL (na camada de infraestrutura).
 */
public interface UsuarioRepository {

    Usuario salvar(Usuario usuario);

    Optional<Usuario> porEmail(String email);

    Optional<Usuario> porId(UUID id);

    /** Busca travando o usuário até o fim da transação (SELECT ... FOR UPDATE). */
    Optional<Usuario> porIdParaAtualizar(UUID id);

    /**
     * Grava só a sessão atual da conta, sem tocar no resto; {@link #salvar} nunca a altera. Assim um login e uma mudança
     * de perfil simultâneos não desfazem um ao outro. Falso se a conta não existe.
     */
    boolean registrarSessao(String email, UUID sessao);

    /** Por nome, em ordem alfabética. */
    List<Usuario> listarTodos();

    /** Quantos usuários têm este perfil, ativos ou não (um perfil em uso, mesmo por desativado, não se exclui). */
    long contarPorPerfil(UUID perfilId);

    /** Quantos usuários ativos têm este perfil (o sistema precisa de ao menos um Administrador ativo). */
    long contarAtivosPorPerfil(UUID perfilId);
}
