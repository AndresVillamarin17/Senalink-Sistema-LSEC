package ec.edu.uce.senalink.error;

import ec.edu.uce.senalink.dto.Mensajes;
import ec.edu.uce.senalink.entity.Accion;
import ec.edu.uce.senalink.entity.Nivel;
import ec.edu.uce.senalink.entity.RolUsuario;
import ec.edu.uce.senalink.service.AuditoriaService;
import ec.edu.uce.senalink.service.Evento;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.async.AsyncRequestNotUsableException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import tools.jackson.databind.exc.MismatchedInputException;

/**
 * Convierte los errores en respuestas en español con la forma {"detail": ...}.
 * Los errores de validación llevan una lista de {loc, msg, type} y nunca repiten el dato recibido.
 */
@RestControllerAdvice
public class ManejadorErrores {
    private static final Logger log = LoggerFactory.getLogger(ManejadorErrores.class);
    private static final Map<Integer, String> MENSAJES = Map.of(
            400, "Petición no válida",
            404, "No encontrado",
            405, "Método no permitido",
            406, "Formato de respuesta no disponible",
            413, "El contenido enviado es demasiado grande",
            415, "Tipo de contenido no admitido");

    private final AuditoriaService auditoria;

    public ManejadorErrores(AuditoriaService auditoria) {
        this.auditoria = auditoria;
    }

    public record Respuesta(Object detail) {
    }

    public record ErrorCampo(List<Object> loc, String msg, String type) {
    }

    @ExceptionHandler
    ResponseEntity<Respuesta> previsto(ApiException ex) {
        ResponseEntity.BodyBuilder respuesta = ResponseEntity.status(ex.getEstado());
        if (ex.getEstado() == HttpStatus.UNAUTHORIZED) {
            respuesta.header(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        }
        return respuesta.body(new Respuesta(ex.getMessage()));
    }

    // ---- validación (422)
    @ExceptionHandler
    ResponseEntity<Respuesta> cuerpoNoValido(MethodArgumentNotValidException ex) {
        return noValido(ex.getBindingResult().getFieldErrors().stream()
                .map(e -> new ErrorCampo(List.of("body", enSnakeCase(e.getField())), e.getDefaultMessage(),
                        "NotNull".equals(e.getCode()) ? "missing" : "value_error"))
                .sorted(Comparator.comparing((ErrorCampo e) -> e.loc().toString()).thenComparing(ErrorCampo::msg))
                .toList());
    }

    @ExceptionHandler
    ResponseEntity<Respuesta> parametroFueraDeRango(HandlerMethodValidationException ex) {
        List<ErrorCampo> errores = new ArrayList<>();
        ex.getParameterValidationResults().forEach(r -> {
            String nombre = nombreDe(r.getMethodParameter());
            for (MessageSourceResolvable e : r.getResolvableErrors()) {
                errores.add(new ErrorCampo(List.of("query", nombre), e.getDefaultMessage(), "value_error"));
            }
        });
        return noValido(errores);
    }

    @ExceptionHandler
    ResponseEntity<Respuesta> parametroDeOtroTipo(MethodArgumentTypeMismatchException ex) {
        String lugar = ex.getParameter().hasParameterAnnotation(PathVariable.class) ? "path" : "query";
        return noValido(List.of(new ErrorCampo(List.of(lugar, ex.getName()), mensajeDeTipo(ex.getRequiredType()),
                "type_error")));
    }

    @ExceptionHandler
    ResponseEntity<Respuesta> archivoFaltante(MissingServletRequestPartException ex) {
        return falta("body", ex.getRequestPartName());
    }

    @ExceptionHandler
    ResponseEntity<Respuesta> parametroFaltante(MissingServletRequestParameterException ex) {
        return falta("query", ex.getParameterName());
    }

    @ExceptionHandler
    ResponseEntity<Respuesta> jsonNoLegible(HttpMessageNotReadableException ex) {
        if (ex.getCause() instanceof MismatchedInputException causa && !causa.getPath().isEmpty()) {
            List<Object> loc = new ArrayList<>(List.of("body"));
            causa.getPath().forEach(p -> loc.add(p.getPropertyName() != null ? p.getPropertyName() : p.getIndex()));
            return noValido(List.of(new ErrorCampo(loc, mensajeDeTipo(causa.getTargetType()), "type_error")));
        }
        if (ex.getCause() instanceof MismatchedInputException) {
            return noValido(List.of(new ErrorCampo(List.of("body"), "Formato de datos no válido", "model_type")));
        }
        if (ex.getCause() == null) {
            return noValido(List.of(new ErrorCampo(List.of("body"), Mensajes.OBLIGATORIO, "missing")));
        }
        return noValido(List.of(new ErrorCampo(List.of("body"), "El cuerpo de la petición no es un JSON válido",
                "json_invalid")));
    }

    /** Una operación con archivo llegó sin formulario multipart. */
    @ExceptionHandler
    ResponseEntity<Respuesta> sinFormulario(MultipartException ex) {
        return falta("body", "archivo");
    }

    // ---- otros
    @ExceptionHandler
    ResponseEntity<Respuesta> demasiadoGrande(MaxUploadSizeExceededException ex) {
        return ResponseEntity.status(HttpStatus.CONTENT_TOO_LARGE).body(new Respuesta(MENSAJES.get(413)));
    }

    /** El cliente cerró la conexión mientras recibía la respuesta: no hay a quién responder. */
    @ExceptionHandler
    void clienteDesconectado(AsyncRequestNotUsableException ex) {
        log.debug("El cliente cerró la conexión");
    }

    @ExceptionHandler
    ResponseEntity<Respuesta> inesperado(Exception ex, HttpServletRequest peticion) {
        if (ex instanceof ErrorResponse error && error.getStatusCode().is4xxClientError()) {
            int estado = error.getStatusCode().value();
            return ResponseEntity.status(estado).headers(error.getHeaders())
                    .body(new Respuesta(MENSAJES.getOrDefault(estado, "Petición no válida")));
        }
        log.error("Error no controlado en {} {}", peticion.getMethod(), peticion.getRequestURI(), ex);
        try {
            // En la bitácora solo quedan la ruta y el tipo de error, nunca el contenido de la petición.
            auditoria.registrar(Evento.de(Accion.ERROR_SERVIDOR).nivel(Nivel.ERROR)
                    .detalle("ruta", peticion.getRequestURI())
                    .detalle("metodo", peticion.getMethod())
                    .detalle("error", ex.getClass().getSimpleName()));
        } catch (RuntimeException fallo) {
            log.error("No se pudo registrar el error en la bitácora: {}", fallo.getClass().getSimpleName());
        }
        return ResponseEntity.internalServerError().body(new Respuesta("Error interno del servidor"));
    }

    private static ResponseEntity<Respuesta> falta(String lugar, String nombre) {
        return noValido(List.of(new ErrorCampo(List.of(lugar, nombre), Mensajes.OBLIGATORIO, "missing")));
    }

    private static ResponseEntity<Respuesta> noValido(List<ErrorCampo> errores) {
        return ResponseEntity.unprocessableContent().body(new Respuesta(errores));
    }

    private static String nombreDe(MethodParameter parametro) {
        RequestParam anotacion = parametro.getParameterAnnotation(RequestParam.class);
        return anotacion != null && !anotacion.name().isEmpty() ? anotacion.name() : parametro.getParameterName();
    }

    private static String enSnakeCase(String nombre) {
        return nombre.replaceAll("([A-Z])", "_$1").toLowerCase(Locale.ROOT);
    }

    private static String mensajeDeTipo(Class<?> tipo) {
        if (tipo == null) {
            return "Valor no válido";
        }
        if (tipo.isEnum()) {
            return "Valor no permitido. Valores válidos: " + Arrays.stream(tipo.getEnumConstants())
                    .map(v -> "'" + (v instanceof RolUsuario rol ? rol.valor() : v instanceof Nivel n ? n.valor() : v) + "'")
                    .collect(Collectors.joining(", "));
        }
        if (tipo == Integer.class || tipo == int.class || tipo == Long.class || tipo == long.class) {
            return "Debe ser un número entero";
        }
        if (tipo == Double.class || tipo == double.class) {
            return "Debe ser un número";
        }
        if (tipo == Boolean.class || tipo == boolean.class) {
            return "Debe ser verdadero o falso";
        }
        if (tipo == String.class) {
            return "Debe ser texto";
        }
        if (tipo == Instant.class) {
            return "Fecha u hora no válida";
        }
        return List.class.isAssignableFrom(tipo) ? "Debe ser una lista" : "Formato de datos no válido";
    }
}
