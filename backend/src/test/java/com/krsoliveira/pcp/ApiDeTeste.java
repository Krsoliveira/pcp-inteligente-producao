package com.krsoliveira.pcp;

import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;

/** Chama a API de verdade, pela rede, e devolve a resposta inteira: status de erro não vira exceção. */
public class ApiDeTeste {

    private final RestTestClient cliente;

    ApiDeTeste(RestTestClient cliente) {
        this.cliente = cliente;
    }

    public <T> ResponseEntity<T> getForEntity(String caminho, Class<T> tipo, Object... variaveis) {
        return exchange(caminho, HttpMethod.GET, HttpEntity.EMPTY, tipo, variaveis);
    }

    public <T> T getForObject(String caminho, Class<T> tipo, Object... variaveis) {
        return getForEntity(caminho, tipo, variaveis).getBody();
    }

    /** @param pedido o corpo, ou um {@link HttpEntity} com corpo e cabeçalhos */
    public <T> ResponseEntity<T> postForEntity(String caminho, Object pedido, Class<T> tipo, Object... variaveis) {
        HttpEntity<?> entidade = pedido instanceof HttpEntity<?> pronta ? pronta : new HttpEntity<>(pedido);
        return exchange(caminho, HttpMethod.POST, entidade, tipo, variaveis);
    }

    public <T> ResponseEntity<T> exchange(String caminho, HttpMethod metodo, HttpEntity<?> pedido, Class<T> tipo,
                                          Object... variaveis) {
        RestTestClient.RequestBodySpec requisicao = cliente.method(metodo).uri(caminho, variaveis);
        if (pedido != null) {
            requisicao.headers(cabecalhos -> cabecalhos.putAll(pedido.getHeaders()));
            if (pedido.getBody() != null) {
                requisicao.body(pedido.getBody());
            }
        }
        EntityExchangeResult<T> resultado = requisicao.exchange().returnResult(tipo);
        return ResponseEntity.status(resultado.getStatus()).headers(resultado.getResponseHeaders())
                .body(resultado.getResponseBody());
    }
}
