package ec.edu.uce.senalink.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;

class AuditoriaServiceTest {
    @Test
    void elDetalleDescartaDatosProhibidos() {
        assertThat(AuditoriaService.limpiar(Map.of("ok", 1, "password", "x", "Mensaje", "hola", "imagen", "x")))
                .isEqualTo(Map.of("ok", 1));
    }
}
