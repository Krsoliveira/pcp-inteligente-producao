package com.krsoliveira.pcp.infrastructure.web;

import com.krsoliveira.pcp.BancoDeTesteIsolado;
import com.krsoliveira.pcp.infrastructure.web.dto.ConsumoDeOrdensResponse;
import com.krsoliveira.pcp.infrastructure.web.dto.LancarConsumoRequest;
import com.krsoliveira.pcp.infrastructure.web.dto.RegistrarNotaFiscalRequest;
import java.io.IOException;
import java.lang.reflect.RecordComponent;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import tools.jackson.core.type.TypeReference;
import tools.jackson.core.util.DefaultIndenter;
import tools.jackson.core.util.DefaultPrettyPrinter;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Fotografia do contrato da API: o OpenAPI que a aplicação expõe tem que ser igual ao versionado em
 * {@code docs/api/openapi.json}. Mudou a API, muda o arquivo no mesmo PR, e o diff dele mostra ao revisor o que mudou
 * no contrato. O CI compara o arquivo da base com o do PR e recusa mudança que quebre clientes (oasdiff).
 *
 * <p>Para atualizar o arquivo depois de mudar a API: {@code mvn -Dtest=ContratoDaApiTest -Dcontrato.atualizar=true test}
 * (na pasta backend, com o Docker ligado), e revise o diff antes de commitar.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@BancoDeTesteIsolado
@AutoConfigureTestRestTemplate
class ContratoDaApiTest {

    /** Relativo à pasta backend, onde o Maven roda os testes. */
    private static final Path CONTRATO = Path.of("..", "docs", "api", "openapi.json");
    private static final String PROPRIEDADE_ATUALIZAR = "contrato.atualizar";
    private static final String COMO_ATUALIZAR = "O contrato da API mudou e docs/api/openapi.json não. Atualize com "
            + "'mvn -Dtest=ContratoDaApiTest -Dcontrato.atualizar=true test' (pasta backend) e revise o diff.";

    /** Chaves ordenadas, recuo de 2 espaços e quebra de linha LF: o mesmo arquivo no Windows e no Linux do CI. */
    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
            .build();

    @Autowired
    private TestRestTemplate rest;

    @Test
    @DisplayName("o contrato que a API expõe é o versionado em docs/api/openapi.json")
    void contratoVersionadoEstaEmDia() throws IOException {
        String atual = normalizar(rest.getForObject("/v3/api-docs", String.class));

        if (Boolean.getBoolean(PROPRIEDADE_ATUALIZAR)) {
            Files.createDirectories(CONTRATO.getParent());
            Files.writeString(CONTRATO, atual);
        }

        assertThat(CONTRATO).as(COMO_ATUALIZAR).exists();
        // O git pode entregar o arquivo com CRLF no Windows; o conteúdo é comparado em LF.
        assertThat(Files.readString(CONTRATO).replace("\r\n", "\n")).as(COMO_ATUALIZAR).isEqualTo(atual);
    }

    @ParameterizedTest(name = "{0} descreve {1}")
    @DisplayName("os tipos que dividiam o nome são documentados com os próprios campos")
    @MethodSource("tiposQueDividiamONome")
    void cadaTipoComOsPropriosCampos(String schema, Class<?> tipo) {
        Map<String, Object> contrato = JSON.readValue(rest.getForObject("/v3/api-docs", String.class),
                new TypeReference<Map<String, Object>>() { });
        Map<String, Map<String, Map<String, Map<String, Object>>>> componentes =
                (Map<String, Map<String, Map<String, Map<String, Object>>>>) contrato.get("components");

        assertThat(componentes.get("schemas").get(schema).get("properties").keySet()).containsExactlyInAnyOrder(
                Arrays.stream(tipo.getRecordComponents()).map(RecordComponent::getName).toArray(String[]::new));
    }

    static Stream<Arguments> tiposQueDividiamONome() {
        return Stream.of(
                Arguments.of("LinhaDoRelatorioDeConsumo", ConsumoDeOrdensResponse.Linha.class),
                Arguments.of("LinhaDoLancamentoDeConsumo", LancarConsumoRequest.Linha.class),
                Arguments.of("ItemAdicionalDeConsumo", LancarConsumoRequest.Item.class),
                Arguments.of("ItemDaNotaFiscal", RegistrarNotaFiscalRequest.Item.class));
    }

    /** Tira o endereço do servidor (a porta muda a cada execução) e ordena as chaves para o texto ser estável. */
    private static String normalizar(String openApi) {
        Map<String, Object> contrato = JSON.readValue(openApi, new TypeReference<Map<String, Object>>() { });
        contrato.remove("servers");
        DefaultPrettyPrinter formato = new DefaultPrettyPrinter()
                .withObjectIndenter(new DefaultIndenter("  ", "\n"))
                .withArrayIndenter(new DefaultIndenter("  ", "\n"));
        return JSON.writer().with(formato).writeValueAsString(contrato) + "\n";
    }
}
