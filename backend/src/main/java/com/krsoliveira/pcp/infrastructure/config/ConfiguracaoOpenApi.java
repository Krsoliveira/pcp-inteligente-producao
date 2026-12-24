package com.krsoliveira.pcp.infrastructure.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import java.util.List;
import java.util.Map;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Metadados exibidos no Swagger UI ({@code /swagger-ui.html}).
 * Inclui o esquema de autenticação Bearer JWT para que o botão
 * "Authorize" apareça e permita testar endpoints protegidos.
 */
@Configuration
public class ConfiguracaoOpenApi {

    private static final String LISTA_EXTENSIVEL = "x-extensible-enum";

    /** Respostas cuja lista de valores cresce a cada funcionalidade: entidades e ações da trilha, permissões e relatórios. */
    private static final Map<String, List<String>> CAMPOS_QUE_CRESCEM = Map.of(
            "EventoAuditoriaResponse", List.of("acao", "tipoEntidade"),
            "LayoutDeRelatorioResponse", List.of("relatorio"),
            "PerfilAcessoResponse", List.of("permissoes"),
            "UsuarioLogadoResponse", List.of("permissoes"));

    @Bean
    OpenAPI openApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Plataforma Inteligente de PCP e Produção — API")
                        .description("API de planejamento e controle de produção com apoio de IA.")
                        .version("v1"))
                .addSecurityItem(new SecurityRequirement().addList("Bearer"))
                .components(new Components()
                        .addSecuritySchemes(
                                "Bearer",
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("JWT")
                                        .description("Token obtido em POST /api/v1/auth/login")));
    }

    /**
     * Nas respostas, as entidades e as ações da trilha, as permissões e os relatórios são listas extensíveis: quem usa a
     * API precisa aceitar um valor que ainda não conhece (ADR-0041 e ADR-0043). Na entrada, a lista continua fechada.
     */
    @Bean
    OpenApiCustomizer listasExtensiveisNasRespostas() {
        return openApi -> CAMPOS_QUE_CRESCEM.forEach(
                (resposta, campos) -> campos.forEach(campo -> tornarExtensivel((Schema<?>) openApi.getComponents()
                        .getSchemas()
                        .get(resposta)
                        .getProperties()
                        .get(campo))));
    }

    private static void tornarExtensivel(Schema<?> campo) {
        Schema<?> valor = campo.getItems() == null ? campo : campo.getItems();
        valor.addExtension(LISTA_EXTENSIVEL, List.copyOf(valor.getEnum()));
        valor.setEnum(null);
    }
}
