package ec.edu.uce.senalink.seguridad;

import ec.edu.uce.senalink.entity.RolUsuario;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Roles que pueden usar la operación. En el método manda sobre la clase. */
@Documented
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
public @interface Roles {
    RolUsuario[] value();
}
