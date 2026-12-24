package com.krsoliveira.pcp.infrastructure.web;

import com.krsoliveira.pcp.application.auth.AbrirSessao;
import com.krsoliveira.pcp.application.auth.RegistrarUsuario;
import com.krsoliveira.pcp.infrastructure.security.EventosDeSeguranca;
import com.krsoliveira.pcp.infrastructure.security.JwtService;
import com.krsoliveira.pcp.infrastructure.web.dto.LoginRequest;
import com.krsoliveira.pcp.infrastructure.web.dto.RegistrarRequest;
import com.krsoliveira.pcp.infrastructure.web.dto.TokenResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints PÚBLICOS de autenticação — não exigem token JWT.
 *
 * POST /api/v1/auth/registrar — cria um novo usuário PLANEJADOR (201).
 * POST /api/v1/auth/login     — valida credenciais e devolve um JWT Bearer (200).
 */
@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Autenticação", description = "Registro de usuários e geração de tokens JWT")
public class AuthController {

    private final RegistrarUsuario registrarUsuario;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final AbrirSessao abrirSessao;

    public AuthController(
            RegistrarUsuario registrarUsuario,
            AuthenticationManager authenticationManager,
            JwtService jwtService,
            AbrirSessao abrirSessao) {
        this.registrarUsuario = registrarUsuario;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.abrirSessao = abrirSessao;
    }

    @PostMapping("/registrar")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            summary = "Registra um novo usuário com o perfil padrão do autocadastro",
            description = "Cria a conta e devolve 201 sem corpo. Use /login para obter o token. "
                    + "O cadastro público sempre recebe o perfil padrão (só consulta, ADR-0020) — um campo "
                    + "'perfil' enviado é ignorado; quem muda o perfil é um gestor.")
    public void registrar(@Valid @RequestBody RegistrarRequest request) {
        // O perfil é decidido no servidor, nunca pelo cliente.
        registrarUsuario.autocadastrar(request.nome(), request.email(), request.senha());
    }

    @PostMapping("/login")
    @Operation(
            summary = "Autentica o usuário e devolve um token JWT Bearer",
            description =
                    "Envie o token no cabeçalho: Authorization: Bearer {token}. Cada conta tem uma sessão por vez: "
                            + "o login encerra a sessão anterior, que passa a receber 401 com o código SESSAO_SUBSTITUIDA.")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.email(), request.senha()));
        } catch (AuthenticationException e) {
            // A resposta continua igual para quem tenta (não revela se a conta existe); o log diz o motivo real.
            EventosDeSeguranca.loginRecusado(
                    request.email(), e instanceof DisabledException ? "usuario_desativado" : "credenciais_invalidas");
            throw e;
        }
        UUID sessao = abrirSessao.executar(request.email());
        EventosDeSeguranca.loginComSucesso(request.email());
        return new TokenResponse(jwtService.gerarToken(request.email(), sessao));
    }
}
