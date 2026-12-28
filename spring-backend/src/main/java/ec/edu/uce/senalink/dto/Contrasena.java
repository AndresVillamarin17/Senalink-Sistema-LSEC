package ec.edu.uce.senalink.dto;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

/** RF-11: al menos 8 caracteres, con letras y números. bcrypt solo admite 72 bytes. */
@Documented
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = Contrasena.Validador.class)
public @interface Contrasena {
    String message() default "Contraseña no válida";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validador implements ConstraintValidator<Contrasena, String> {
        private static final Pattern LETRA = Pattern.compile("[A-Za-zÁÉÍÓÚÜÑáéíóúüñ]");
        private static final Pattern NUMERO = Pattern.compile("[0-9]");

        @Override
        public boolean isValid(String clave, ConstraintValidatorContext contexto) {
            String error = clave == null ? null : revisar(clave);
            if (error == null) {
                return true;
            }
            contexto.disableDefaultConstraintViolation();
            contexto.buildConstraintViolationWithTemplate(error).addConstraintViolation();
            return false;
        }

        private static String revisar(String clave) {
            if (clave.length() < 8) {
                return "La contraseña debe tener al menos 8 caracteres";
            }
            if (clave.getBytes(StandardCharsets.UTF_8).length > 72) {
                return "La contraseña no puede superar los 72 bytes";
            }
            if (!LETRA.matcher(clave).find() || !NUMERO.matcher(clave).find()) {
                return "La contraseña debe contener letras y números";
            }
            return null;
        }
    }
}
