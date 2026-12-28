package ec.edu.uce.senalink.error;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import ec.edu.uce.senalink.service.AuditoriaService;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class ManejadorErroresTest {
    private final AuditoriaService auditoria = mock(AuditoriaService.class);
    private final ManejadorErrores manejador = new ManejadorErrores(auditoria);

    @Test
    void unErrorInesperadoSeRegistraYNoRevelaElDetalle() {
        var respuesta = manejador.inesperado(new IllegalStateException("detalle interno secreto"),
                new MockHttpServletRequest("GET", "/api/algo"));
        assertThat(respuesta.getStatusCode().value()).isEqualTo(500);
        assertThat(respuesta.getBody().detail()).isEqualTo("Error interno del servidor");
        verify(auditoria).registrar(any());
    }

    @Test
    void respondeAunqueLaBitacoraFalle() {
        doThrow(new IllegalStateException()).when(auditoria).registrar(any());
        var respuesta = manejador.inesperado(new RuntimeException(), new MockHttpServletRequest("GET", "/api/algo"));
        assertThat(respuesta.getStatusCode().value()).isEqualTo(500);
    }
}
