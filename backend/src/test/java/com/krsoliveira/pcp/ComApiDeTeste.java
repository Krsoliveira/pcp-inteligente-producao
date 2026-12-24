package com.krsoliveira.pcp;

import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.context.annotation.Import;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Deixa um {@link ApiDeTeste} pronto para injeção, apontado para a porta em que a aplicação subiu. */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@AutoConfigureRestTestClient
@Import(ApiDeTeste.class)
public @interface ComApiDeTeste {
}
