package com.krsoliveira.pcp.infrastructure.web.dto;

import com.krsoliveira.pcp.domain.RegraDeNegocioException;
import com.krsoliveira.pcp.domain.fornecedor.Cnpj;
import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** CNPJ em branco ou válido. A regra é a do domínio; aqui o erro vira 400, no campo, em vez de 422. */
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = CnpjValido.Validador.class)
public @interface CnpjValido {

    String message() default "CNPJ inválido. Confira os 14 caracteres";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    /** Pergunta ao domínio se o CNPJ é válido. */
    class Validador implements ConstraintValidator<CnpjValido, String> {

        @Override
        public boolean isValid(String cnpj, ConstraintValidatorContext contexto) {
            try {
                Cnpj.validar(cnpj);
                return true;
            } catch (RegraDeNegocioException e) {
                return false;
            }
        }
    }
}
