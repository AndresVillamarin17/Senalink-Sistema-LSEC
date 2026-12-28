package ec.edu.uce.senalink.dto;

import ec.edu.uce.senalink.entity.Nivel;
import ec.edu.uce.senalink.entity.RegistroActividad;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/** Entradas y salidas de la bitácora (RNF-07). */
public final class Registros {
    private Registros() {
    }

    public record RegistroOut(Long id, Instant fecha, Integer usuarioId, String usuarioTexto, String nivel,
                              String accion, String entidad, String entidadId, Map<String, Object> detalle,
                              String ip) {
        public static RegistroOut de(RegistroActividad r) {
            return new RegistroOut(r.getId(), r.getFecha(), r.getUsuarioId(), r.getUsuarioTexto(), r.getNivel(),
                    r.getAccion(), r.getEntidad(), r.getEntidadId(), r.getDetalle(), r.getIp());
        }
    }

    public record RegistrosPagina(long total, int limite, long desplazamiento, List<RegistroOut> items) {
    }

    public record Filtro(String accion, Nivel nivel, Integer usuarioId, Instant desde, Instant hasta) {
    }

    /** RF-04: solo el tipo de error. Cualquier otro dato que llegue se ignora. */
    public record ErrorReconocimientoIn(
            @NotNull(message = Mensajes.OBLIGATORIO) @Pattern(regexp = "baja_confianza|sin_coincidencia|sin_manos|modelo_no_disponible|camara",
                    message = "El formato no es válido") String tipo,
            @Min(value = 1, message = Mensajes.MAYOR_IGUAL) @Max(value = 100, message = Mensajes.MENOR_IGUAL)
            Integer intentosSeguidos) {
    }
}
