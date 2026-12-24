package com.krsoliveira.pcp.arquitetura;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/** Regras para o código de teste; as da aplicação ficam em {@link ArquiteturaTest}. */
@AnalyzeClasses(packages = "com.krsoliveira.pcp", importOptions = ImportOption.OnlyIncludeTests.class)
class ArquiteturaDosTestesTest {

    @ArchTest
    static final ArchRule semClienteObsoleto = noClasses()
            .should()
            .dependOnClassesThat()
            .haveSimpleName("TestRestTemplate")
            .because("ficou obsoleto no Spring Boot 4.2 (ADR-0047); use @ComApiDeTeste e ApiDeTeste");
}
