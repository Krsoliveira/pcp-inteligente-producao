package com.krsoliveira.pcp.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.krsoliveira.pcp.ApiDeTeste;
import com.krsoliveira.pcp.BancoDeTesteIsolado;
import com.krsoliveira.pcp.ComApiDeTeste;
import com.krsoliveira.pcp.infrastructure.security.JwtService;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/** Sessão única por usuário (ADR-0046): os critérios de aceite da spec 2026-12-sessao-unica, no banco real. */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "app.admin.nome=Administrador de Teste",
            "app.admin.email=admin@pcp.com",
            "app.admin.senha=Senha@123",
            "pcp.seguranca.rate-limit.login=1000",
            "pcp.seguranca.rate-limit.registrar=1000",
            "pcp.seguranca.rate-limit.trocar-senha=1000"
        })
@BancoDeTesteIsolado
@ComApiDeTeste
@SuppressWarnings({"unchecked", "rawtypes"})
class SessaoUnicaApiTest {

    private static final String ACESSOS = "/api/v1/acessos";
    private static final String SENHA = "Senha@12345";
    private static final String SENHA_NOVA = "Senha@12345!nova";
    private static final int RODADAS = 10;
    private static final long PARA_O_SEGUNDO_VIRAR_MS = 1_100;
    private static final long VENCIDO_HA_UM_MINUTO_MS = -60_000;

    @Autowired
    private ApiDeTeste rest;

    @Autowired
    private JwtService jwtService;

    @Value("${app.jwt.secret}")
    private String segredo;

    private final ListAppender<ILoggingEvent> registros = new ListAppender<>();
    private Logger logDeSeguranca;

    @BeforeEach
    void ouvirOLog() {
        logDeSeguranca = (Logger) LoggerFactory.getLogger("pcp.seguranca");
        logDeSeguranca.setLevel(Level.INFO);
        registros.start();
        logDeSeguranca.addAppender(registros);
    }

    @AfterEach
    void pararDeOuvir() {
        logDeSeguranca.detachAppender(registros);
        registros.stop();
    }

    @Test
    @DisplayName("CA-01: o login novo vale, e a sessão anterior recebe 401 com o código")
    void loginNovoEncerraOAnterior() {
        String email = cadastrar("ca01@teste.local");
        String antiga = login(email);
        String nova = login(email);

        ResponseEntity<Map> recusada = eu(antiga);

        exigirSubstituida(recusada);
        assertThat(recusada.getHeaders().getContentType().isCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .isTrue();
        assertThat(recusada.getBody()).containsEntry("status", 401).containsKeys("title", "detail");
        assertThat(eu(nova).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    @DisplayName("CA-02: a sessão substituída não grava nada")
    void sessaoSubstituidaNaoGrava() {
        String email = cadastrar("ca02@teste.local");
        String antiga = login(email);
        login(email);

        exigirSubstituida(trocarSenha(antiga));

        assertThat(tentarLogin(email, SENHA_NOVA).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(tentarLogin(email, SENHA).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    @DisplayName(
            "CA-03: errar a senha da conta não encerra a sessão de quem está dentro (o limite de tentativas está em SessaoComLimiteDeLoginApiTest)")
    void loginRecusadoNaoEncerraSessao() {
        String email = cadastrar("ca03@teste.local");
        String sessao = login(email);

        assertThat(tentarLogin(email, "SenhaErrada@999").getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);

        assertThat(eu(sessao).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    @DisplayName("CA-04: token vencido, adulterado ou assinado com outra chave recebe 401 sem o código")
    void tokenInvalidoNaoRevelaASessao() {
        String email = cadastrar("ca04@teste.local");
        String antiga = login(email);
        login(email);

        exigirSemCodigo(eu(new JwtService(segredo, VENCIDO_HA_UM_MINUTO_MS).gerarToken(email, UUID.randomUUID())));
        exigirSemCodigo(eu(new JwtService("x".repeat(64), 60_000).gerarToken(email, UUID.randomUUID())));
        exigirSemCodigo(eu(antiga.substring(0, antiga.lastIndexOf('.') + 1) + "A".repeat(43)));
    }

    @Test
    @DisplayName("CA-04: sessão antiga de quem depois trocou a senha, ou foi desativado, recebe 401 sem o código")
    void contaQueMudouNaoRevelaASessao() throws InterruptedException {
        String trocou = cadastrar("ca04.trocou@teste.local");
        String antigaDeQuemTrocou = login(trocou);
        String atualDeQuemTrocou = login(trocou);
        String desativado = cadastrar("ca04.desativado@teste.local");
        String antigaDoDesativado = login(desativado);
        login(desativado);

        Thread.sleep(PARA_O_SEGUNDO_VIRAR_MS);
        assertThat(trocarSenha(atualDeQuemTrocou).getStatusCode().is2xxSuccessful())
                .isTrue();
        acaoDoAdmin(desativado, "/desativar");

        exigirSemCodigo(eu(antigaDeQuemTrocou));
        exigirSemCodigo(eu(antigaDoDesativado));
    }

    @Test
    @DisplayName("CA-05: o token emitido antes da sessão única vale até o próximo login da conta")
    void tokenSemSessaoValeAteOProximoLogin() {
        String email = cadastrar("ca05@teste.local");
        String semSessao = jwtService.gerarToken(email, null);
        assertThat(eu(semSessao).getStatusCode()).isEqualTo(HttpStatus.OK);

        login(email);

        exigirSubstituida(eu(semSessao));
    }

    @Test
    @DisplayName("CA-06: dois logins simultâneos respondem 200, e só um dos tokens funciona")
    void loginsSimultaneos() throws Exception {
        String email = cadastrar("ca06@teste.local");
        for (int rodada = 0; rodada < RODADAS; rodada++) {
            List<String> tokens = emParalelo(() -> login(email), () -> login(email));

            assertThat(tokens.stream().map(t -> eu(t).getStatusCode().value()).toList())
                    .as("rodada %d", rodada)
                    .containsExactlyInAnyOrder(200, 401);
        }
    }

    @Test
    @DisplayName("CA-07: login e troca de perfil simultâneos valem os dois")
    void loginETrocaDePerfilSimultaneos() throws Exception {
        String email = cadastrar("ca07@teste.local");
        String admin = login("admin@pcp.com", "Senha@123");
        List<Map<String, Object>> perfis = rest.exchange(
                        ACESSOS + "/perfis", HttpMethod.GET, comToken(admin, null), List.class)
                .getBody();
        List<Object> alternados = perfis.stream().map(p -> p.get("id")).limit(2).toList();
        String usuario = ACESSOS + "/usuarios/" + idDoUsuario(admin, email) + "/perfil";
        for (int rodada = 0; rodada < RODADAS; rodada++) {
            Object perfil = alternados.get(rodada % 2);
            List<Object> respostas = emParalelo(
                    () -> login(email),
                    () -> rest.exchange(
                                    usuario, HttpMethod.PATCH, comToken(admin, Map.of("perfilId", perfil)), Map.class)
                            .getStatusCode()
                            .value());

            assertThat(respostas.get(1)).isEqualTo(200);
            assertThat(eu((String) respostas.get(0)).getStatusCode())
                    .as("sessão nova, rodada %d", rodada)
                    .isEqualTo(HttpStatus.OK);
            assertThat(usuario(admin, email).toString())
                    .as("perfil novo, rodada %d", rodada)
                    .contains(perfil.toString());
        }
    }

    @Test
    @DisplayName("CA-08: o login de uma conta não afeta a sessão de outra")
    void outraContaNaoEAfetada() {
        String sessao = login(cadastrar("ca08.a@teste.local"));

        login(cadastrar("ca08.b@teste.local"));

        assertThat(eu(sessao).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    @DisplayName("RN-06: desativar e reativar não trocam a sessão atual")
    void reativarMantemASessaoAtual() {
        String email = cadastrar("rn06@teste.local");
        String antiga = login(email);
        String atual = login(email);

        acaoDoAdmin(email, "/desativar");
        acaoDoAdmin(email, "/reativar");

        exigirSubstituida(eu(antiga));
        assertThat(eu(atual).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    @DisplayName("CA-12: a recusa vai para o log de segurança sem e-mail completo, token nem sessão")
    void recusaVaiParaOLog() {
        String email = cadastrar("ca12@teste.local");
        String antiga = login(email);
        login(email);

        eu(antiga);

        List<String> mensagens =
                registros.list.stream().map(ILoggingEvent::getFormattedMessage).toList();
        assertThat(mensagens)
                .containsOnlyOnce("sessao_substituida usuario=c***@teste.local requisicao=GET /api/v1/acessos/eu");
        assertThat(mensagens).noneMatch(m -> m.contains(email) || m.contains(antiga) || m.contains("sid"));
    }

    @Test
    @DisplayName("quem perdeu a sessão consegue entrar de novo, mesmo enviando o token antigo")
    void tokenAntigoNaoImpedeOLogin() {
        String email = cadastrar("volta@teste.local");
        String antiga = login(email);
        login(email);

        ResponseEntity<Map> resposta = rest.exchange(
                "/api/v1/auth/login",
                HttpMethod.POST,
                comToken(antiga, Map.of("email", email, "senha", SENHA)),
                Map.class);

        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(eu((String) resposta.getBody().get("token")).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    private static void exigirSubstituida(ResponseEntity<Map> resposta) {
        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(resposta.getBody()).containsEntry("codigo", "SESSAO_SUBSTITUIDA");
    }

    private static void exigirSemCodigo(ResponseEntity<Map> resposta) {
        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(resposta.getBody()).isNull();
    }

    private static <T> List<T> emParalelo(Callable<? extends T> primeira, Callable<? extends T> segunda)
            throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            CountDownLatch largada = new CountDownLatch(1);
            Future<T> a = pool.submit(() -> {
                largada.await();
                return primeira.call();
            });
            Future<T> b = pool.submit(() -> {
                largada.await();
                return segunda.call();
            });
            largada.countDown();
            return List.of(a.get(), b.get());
        } finally {
            pool.shutdown();
        }
    }

    private String cadastrar(String email) {
        rest.postForEntity(
                "/api/v1/auth/registrar",
                comToken(null, Map.of("nome", "Pessoa", "email", email, "senha", SENHA)),
                Void.class);
        return email;
    }

    private ResponseEntity<Map> tentarLogin(String email, String senha) {
        return rest.postForEntity(
                "/api/v1/auth/login", comToken(null, Map.of("email", email, "senha", senha)), Map.class);
    }

    private String login(String email) {
        return login(email, SENHA);
    }

    private String login(String email, String senha) {
        return (String) tentarLogin(email, senha).getBody().get("token");
    }

    private ResponseEntity<Map> eu(String token) {
        return rest.exchange(ACESSOS + "/eu", HttpMethod.GET, comToken(token, null), Map.class);
    }

    private ResponseEntity<Map> trocarSenha(String token) {
        return rest.exchange(
                ACESSOS + "/minha-senha",
                HttpMethod.PUT,
                comToken(token, Map.of("senhaAtual", SENHA, "novaSenha", SENHA_NOVA)),
                Map.class);
    }

    private void acaoDoAdmin(String email, String acao) {
        String admin = login("admin@pcp.com", "Senha@123");
        assertThat(rest.exchange(
                                ACESSOS + "/usuarios/" + idDoUsuario(admin, email) + acao,
                                HttpMethod.POST,
                                comToken(admin, null),
                                Void.class)
                        .getStatusCode()
                        .is2xxSuccessful())
                .isTrue();
    }

    private String idDoUsuario(String admin, String email) {
        return (String) usuario(admin, email).get("id");
    }

    private Map<String, Object> usuario(String admin, String email) {
        List<Map<String, Object>> usuarios = rest.exchange(
                        ACESSOS + "/usuarios", HttpMethod.GET, comToken(admin, null), List.class)
                .getBody();
        return usuarios.stream()
                .filter(u -> email.equals(u.get("email")))
                .findFirst()
                .orElseThrow();
    }

    private static HttpEntity<Object> comToken(String token, Object corpo) {
        HttpHeaders cabecalhos = new HttpHeaders();
        cabecalhos.setContentType(MediaType.APPLICATION_JSON);
        if (token != null) {
            cabecalhos.setBearerAuth(token);
        }
        return new HttpEntity<>(corpo, cabecalhos);
    }
}
