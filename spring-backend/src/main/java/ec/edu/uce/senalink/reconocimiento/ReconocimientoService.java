package ec.edu.uce.senalink.reconocimiento;

import ec.edu.uce.senalink.config.SenalinkProperties;
import ec.edu.uce.senalink.entity.Accion;
import ec.edu.uce.senalink.entity.Nivel;
import ec.edu.uce.senalink.reconocimiento.ClasificadorSenas.NoDisponibleException;
import ec.edu.uce.senalink.reconocimiento.ClasificadorSenas.Prediccion;
import ec.edu.uce.senalink.reconocimiento.ClasificadorSenas.SecuenciaInsuficienteException;
import ec.edu.uce.senalink.service.AuditoriaService;
import ec.edu.uce.senalink.service.ComunicacionService;
import ec.edu.uce.senalink.service.Evento;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Coordina el reconocimiento de una secuencia (RF-03).
 * Los landmarks se usan solo en memoria: no se guardan ni se registran. No accede a datos de usuarios (RNF-08).
 */
@Service
public class ReconocimientoService {
    private static final Logger REGISTRO = LoggerFactory.getLogger(ReconocimientoService.class);
    /** RF-03: parte mínima de fotogramas con puntos de mano. */
    private static final double MINIMO_CON_MANO = 0.8;
    private static final int MAX_DETALLES = 25;

    private final JsonMapper json;
    private final ClasificadorSenas clasificador;
    private final ComunicacionService comunicacion;
    private final AuditoriaService auditoria;
    private final SenalinkProperties propiedades;

    public ReconocimientoService(JsonMapper json, ClasificadorSenas clasificador, ComunicacionService comunicacion,
                                 AuditoriaService auditoria, SenalinkProperties propiedades) {
        this.json = json;
        this.clasificador = clasificador;
        this.comunicacion = comunicacion;
        this.auditoria = auditoria;
        this.propiedades = propiedades;
    }

    public sealed interface Respuesta {
    }

    /** La secuencia es válida, pero la expresión todavía no se confirma: faltan secuencias iguales seguidas. */
    public record Acuse(String type, String schemaVersion, String sequenceId, String status) implements Respuesta {
    }

    /** Estado "recognized" o "rejected". En "rejected" el código y el texto son null (RF-04). */
    public record Resultado(String type, String schemaVersion, String sequenceId, String status,
                            String expressionCode, String expressionText, double confidence) implements Respuesta {
    }

    public record Rechazo(String type, String schemaVersion, String sequenceId, String code, String message,
                          List<ContratoLandmarks.Detalle> details, boolean detailsTruncated) implements Respuesta {
    }

    Respuesta procesar(String mensaje, Seguimiento seguimiento) {
        JsonNode contenido;
        try {
            contenido = json.readTree(mensaje);
        } catch (JacksonException e) {
            return rechazo("invalid_json", "El mensaje no contiene JSON válido.", null, List.of());
        }
        ContratoLandmarks.Revision revision = ContratoLandmarks.revisar(contenido);
        if (!revision.errores().isEmpty()) {
            return rechazo("invalid_payload", "El mensaje no cumple el contrato de landmarks v1.",
                    revision.sequenceId(), revision.errores());
        }
        if (revision.fotogramasConMano() < MINIMO_CON_MANO * revision.fotogramas()) {
            return sinManos(revision.sequenceId(), seguimiento);
        }
        return reconocer(contenido, revision.sequenceId(), seguimiento);
    }

    private Respuesta reconocer(JsonNode secuencia, String id, Seguimiento seguimiento) {
        Map<String, String> activas;
        Prediccion prediccion;
        try {
            activas = comunicacion.textosActivos();
            prediccion = clasificador.clasificar(secuencia, activas.keySet());
        } catch (SecuenciaInsuficienteException e) {
            return sinManos(id, seguimiento);
        } catch (NoDisponibleException e) {
            return noDisponible(id, seguimiento, e.getMessage());
        } catch (DataAccessException | TransactionException e) {
            return noDisponible(id, seguimiento, "BaseDeDatos");
        }
        seguimiento.servicioRecuperado();

        String codigo = prediccion.codigo();
        if (codigo == null || !activas.containsKey(codigo)
                || prediccion.confianza() < propiedades.umbralConfianza()) {
            seguimiento.reiniciar();
            return resultado(id, "rejected", null, null, prediccion.confianza());
        }
        if (seguimiento.sumar(codigo) < propiedades.confirmaciones()) {
            return new Acuse("validation_ack", ContratoLandmarks.VERSION, id, "validated");
        }
        seguimiento.reiniciar();
        return resultado(id, "recognized", codigo, activas.get(codigo), prediccion.confianza());
    }

    private static Resultado resultado(String id, String estado, String codigo, String texto, double confianza) {
        return new Resultado("classification_result", ContratoLandmarks.VERSION, id, estado, codigo, texto, confianza);
    }

    private static Rechazo sinManos(String id, Seguimiento seguimiento) {
        seguimiento.reiniciar();
        return rechazo("insufficient_hands", "No se vieron las manos durante toda la seña. Repítala con calma "
                + "frente a la cámara.", id, List.of());
    }

    /** RF-03: si el modelo no está disponible se informa y se registra el error, sin los landmarks. */
    private Rechazo noDisponible(String id, Seguimiento seguimiento, String motivo) {
        seguimiento.reiniciar();
        if (seguimiento.esPrimerFallo()) {
            REGISTRO.warn("Servicio de reconocimiento no disponible: {}", motivo);
            try {
                auditoria.registrar(Evento.de(Accion.ERROR_RECONOCIMIENTO).nivel(Nivel.ERROR)
                        .detalle("tipo", "modelo_no_disponible").detalle("motivo", motivo));
            } catch (DataAccessException | TransactionException e) {
                REGISTRO.error("No se pudo guardar el fallo en la bitácora: {}", e.getClass().getSimpleName());
            }
        }
        return rechazo("model_unavailable", "Servicio de reconocimiento no disponible", id, List.of());
    }

    private static Rechazo rechazo(String codigo, String mensaje, String id, List<ContratoLandmarks.Detalle> detalles) {
        return new Rechazo("error", ContratoLandmarks.VERSION, id, codigo, mensaje,
                detalles.stream().limit(MAX_DETALLES).toList(), detalles.size() > MAX_DETALLES);
    }
}
