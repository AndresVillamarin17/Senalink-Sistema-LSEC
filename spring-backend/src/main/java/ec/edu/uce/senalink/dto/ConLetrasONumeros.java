package ec.edu.uce.senalink.dto;

import ec.edu.uce.senalink.util.Textos;
import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Rechaza textos formados solo por espacios o signos. */
@Documented
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = ConLetrasONumeros.Validador.class)
public @interface ConLetrasONumeros {
    String message() default "El texto debe contener letras o números";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validador implements ConstraintValidator<ConLetrasONumeros, String> {
        @Override
        public boolean isValid(String texto, ConstraintValidatorContext contexto) {
            return texto == null || !Textos.normalizar(texto).isEmpty();
        }
    }
}
