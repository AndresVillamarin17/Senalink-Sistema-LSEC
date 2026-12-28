package ec.edu.uce.senalink.reconocimiento;

import ec.edu.uce.senalink.config.SenalinkProperties;
import java.time.Duration;
import java.util.Collection;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Cliente del servicio interno en Python que clasifica las señas (backend/app/inferencia.py). */
@Component
public class ClasificadorSenas {
    private static final Duration ESPERA_CONEXION = Duration.ofSeconds(1);
    private static final Duration ESPERA_RESPUESTA = Duration.ofSeconds(2);

    private final JsonMapper json;
    private final RestClient cliente;

    public ClasificadorSenas(JsonMapper json, SenalinkProperties propiedades) {
        this.json = json;
        SimpleClientHttpRequestFactory conexiones = new SimpleClientHttpRequestFactory();
        conexiones.setConnectTimeout(ESPERA_CONEXION);
        conexiones.setReadTimeout(ESPERA_RESPUESTA);
        cliente = RestClient.builder().baseUrl(propiedades.inferenciaUrl()).requestFactory(conexiones).build();
    }

    /** El código es null si la seña no se parece a ninguna de las entrenadas. */
    public record Prediccion(String codigo, double confianza) {
    }

    /** No hay servicio, no hay modelo entrenado o la respuesta no se entiende. */
    public static class NoDisponibleException extends Exception {
        NoDisponibleException(String motivo) {
            super(motivo);
        }
    }

    /** El servicio no encontró manos en suficientes fotogramas. */
    public static class SecuenciaInsuficienteException extends Exception {
    }

    public Prediccion clasificar(JsonNode secuencia, Collection<String> expresionesActivas)
            throws NoDisponibleException, SecuenciaInsuficienteException {
        // Se envía como bytes para que la petición lleve su tamaño exacto.
        byte[] cuerpo = json.writeValueAsBytes(Map.of("secuencia", secuencia, "expresiones_activas", expresionesActivas));
        Prediccion prediccion;
        try {
            prediccion = cliente.post().uri("/clasificar").contentType(MediaType.APPLICATION_JSON)
                    .body(cuerpo)
                    .retrieve().body(Prediccion.class);
        } catch (HttpClientErrorException.UnprocessableContent e) {
            throw new SecuenciaInsuficienteException();
        } catch (RestClientException e) {
            // Solo se conserva el tipo de fallo: el mensaje podría repetir parte de la petición.
            throw new NoDisponibleException(e.getClass().getSimpleName());
        }
        if (prediccion == null) {
            throw new NoDisponibleException("RespuestaVacia");
        }
        return prediccion;
    }
}
