package ec.edu.uce.senalink.seguridad;

import ec.edu.uce.senalink.config.SenalinkProperties;
import java.util.UUID;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

/** Contraseñas con bcrypt (RNF-05). El formato es compatible con el del backend Python. */
@Component
public class Claves {
    private final BCryptPasswordEncoder bcrypt;
    /** Se compara cuando el usuario no existe, para tardar lo mismo y no revelar qué usuarios hay. */
    private final String hashRelleno;

    public Claves(SenalinkProperties propiedades) {
        bcrypt = new BCryptPasswordEncoder(BCryptPasswordEncoder.BCryptVersion.$2B, propiedades.bcryptRounds());
        hashRelleno = bcrypt.encode("relleno-" + UUID.randomUUID());
    }

    public String cifrar(String clave) {
        return bcrypt.encode(clave);
    }

    public boolean coincide(String clave, String hash) {
        return bcrypt.matches(clave, hash);
    }

    public void compararConRelleno(String clave) {
        bcrypt.matches(clave, hashRelleno);
    }
}
