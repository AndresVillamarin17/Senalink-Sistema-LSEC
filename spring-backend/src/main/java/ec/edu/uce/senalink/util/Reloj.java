package ec.edu.uce.senalink.util;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

public final class Reloj {
    private Reloj() {
    }

    /** Hora actual con microsegundos, la precisión de PostgreSQL. */
    public static Instant ahora() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }
}
