package com.krsoliveira.pcp.infrastructure.web;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.mapping;
import static java.util.stream.Collectors.toList;
import static org.assertj.core.api.Assertions.assertThat;

import io.swagger.v3.oas.annotations.media.Schema;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.core.type.classreading.CachingMetadataReaderFactory;
import org.springframework.util.ClassUtils;

/**
 * O springdoc identifica cada schema só pelo nome simples da classe. Dois tipos com o mesmo nome viram um schema só, e a
 * documentação de um deles passa a mostrar os campos do outro, sem erro nem aviso (ADR-0045).
 */
class NomesDosSchemasTest {

    private static final String CLASSES_DA_API = "classpath*:com/krsoliveira/pcp/infrastructure/web/**/*.class";

    @Test
    @DisplayName("cada tipo da API tem um nome próprio na documentação")
    void nomesNaoSeRepetem() throws IOException {
        Map<String, List<String>> tiposPorNome = tiposDaApi().stream()
                .collect(
                        groupingBy(NomesDosSchemasTest::nomeDoSchema, TreeMap::new, mapping(Class::getName, toList())));
        assertThat(tiposPorNome).containsKeys("LoteResponse", "LancarConsumoRequest");

        tiposPorNome.values().removeIf(tipos -> tipos.size() == 1);

        assertThat(tiposPorNome)
                .as("Dê um nome próprio a cada tipo com @Schema(name = ...)")
                .isEmpty();
    }

    private static List<Class<?>> tiposDaApi() throws IOException {
        CachingMetadataReaderFactory leitor = new CachingMetadataReaderFactory();
        Resource[] arquivos = new PathMatchingResourcePatternResolver().getResources(CLASSES_DA_API);
        List<Class<?>> tipos = new ArrayList<>();
        for (Resource arquivo : arquivos) {
            String nome = leitor.getMetadataReader(arquivo).getClassMetadata().getClassName();
            tipos.add(ClassUtils.resolveClassName(nome, NomesDosSchemasTest.class.getClassLoader()));
        }
        return tipos.stream().filter(tipo -> tipo.isRecord() || tipo.isEnum()).toList();
    }

    private static String nomeDoSchema(Class<?> tipo) {
        Schema schema = tipo.getAnnotation(Schema.class);
        return schema == null || schema.name().isBlank() ? tipo.getSimpleName() : schema.name();
    }
}
