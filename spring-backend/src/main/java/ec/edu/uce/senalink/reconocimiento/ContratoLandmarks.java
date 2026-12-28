package ec.edu.uce.senalink.reconocimiento;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import tools.jackson.databind.JsonNode;

/**
 * Valida el mensaje "landmark_sequence" v1.0 descrito en docs/contratos/landmarks.md.
 * Los errores indican dónde está el problema, pero nunca repiten las coordenadas recibidas.
 */
final class ContratoLandmarks {
    static final String VERSION = "1.0";
    static final int MAX_FOTOGRAMAS = 30;
    static final int PUNTOS_MANO = 21;
    static final int PUNTOS_POSTURA = 33;
    private static final int MAX_ID = 128;

    private static final Set<String> CAMPOS_MENSAJE = Set.of("type", "schema_version", "sequence_id", "frames");
    private static final Set<String> CAMPOS_FOTOGRAMA = Set.of("timestamp_ms", "hands", "pose");
    private static final Set<String> CAMPOS_MANOS = Set.of("left", "right");
    private static final Set<String> CAMPOS_MANO = Set.of("score", "landmarks");
    private static final Set<String> CAMPOS_PUNTO = Set.of("x", "y", "z");
    private static final Set<String> CAMPOS_PUNTO_POSTURA = Set.of("x", "y", "z", "visibility", "presence");

    private final List<Detalle> errores = new ArrayList<>();

    private ContratoLandmarks() {
    }

    record Detalle(List<Object> location, String message, String code) {
    }

    /** Resultado de la validación. Si hay errores, la secuencia no se puede usar. */
    record Revision(String sequenceId, int fotogramas, int fotogramasConMano, List<Detalle> errores) {
    }

    static Revision revisar(JsonNode mensaje) {
        ContratoLandmarks contrato = new ContratoLandmarks();
        int fotogramas = 0;
        int conMano = 0;
        if (contrato.objeto(mensaje, CAMPOS_MENSAJE, List.of())) {
            contrato.literal(mensaje, "type", "landmark_sequence");
            contrato.literal(mensaje, "schema_version", VERSION);
            if (mensaje.has("sequence_id") && leerId(mensaje) == null) {
                contrato.error(List.of("sequence_id"), "Debe ser texto de 1 a " + MAX_ID + " caracteres.", "string");
            }
            JsonNode lista = mensaje.get("frames");
            if (lista != null && contrato.lista(lista, 1, MAX_FOTOGRAMAS, List.of("frames"))) {
                fotogramas = lista.size();
                conMano = contrato.fotogramas(lista);
            }
        }
        return new Revision(leerId(mensaje), fotogramas, conMano, contrato.errores);
    }

    /** Identificador para relacionar la respuesta con la secuencia, o null si no es válido. */
    private static String leerId(JsonNode mensaje) {
        JsonNode id = mensaje.get("sequence_id");
        if (id == null || !id.isString()) {
            return null;
        }
        String texto = id.stringValue().strip();
        return texto.isEmpty() || texto.length() > MAX_ID ? null : texto;
    }

    private int fotogramas(JsonNode lista) {
        int conMano = 0;
        long anterior = -1;
        for (int i = 0; i < lista.size(); i++) {
            JsonNode fotograma = lista.get(i);
            List<Object> lugar = List.of("frames", i);
            if (!objeto(fotograma, CAMPOS_FOTOGRAMA, lugar)) {
                continue;
            }
            JsonNode tiempo = fotograma.get("timestamp_ms");
            if (tiempo != null) {
                if (!tiempo.isIntegralNumber() || !tiempo.canConvertToLong() || tiempo.longValue() < 0) {
                    error(con(lugar, "timestamp_ms"), "Debe ser un entero mayor o igual a 0.", "timestamp");
                } else {
                    if (tiempo.longValue() <= anterior) {
                        error(con(lugar, "timestamp_ms"), "Los tiempos deben ser estrictamente crecientes.",
                                "timestamp_order");
                    }
                    anterior = tiempo.longValue();
                }
            }
            JsonNode manos = fotograma.get("hands");
            if (manos != null && objeto(manos, CAMPOS_MANOS, con(lugar, "hands"))) {
                boolean izquierda = mano(manos.get("left"), con(lugar, "hands", "left"));
                boolean derecha = mano(manos.get("right"), con(lugar, "hands", "right"));
                if (izquierda || derecha) {
                    conMano++;
                }
            }
            JsonNode postura = fotograma.get("pose");
            if (postura != null && !postura.isNull()) {
                puntos(postura, PUNTOS_POSTURA, CAMPOS_PUNTO_POSTURA, con(lugar, "pose"));
            }
        }
        return conMano;
    }

    /** Devuelve true si la mano está presente en el fotograma. */
    private boolean mano(JsonNode mano, List<Object> lugar) {
        if (mano == null || mano.isNull() || !objeto(mano, CAMPOS_MANO, lugar)) {
            return false;
        }
        confianza(mano.get("score"), con(lugar, "score"));
        if (mano.has("landmarks")) {
            puntos(mano.get("landmarks"), PUNTOS_MANO, CAMPOS_PUNTO, con(lugar, "landmarks"));
        }
        return true;
    }

    private void puntos(JsonNode lista, int cantidad, Set<String> campos, List<Object> lugar) {
        if (!lista(lista, cantidad, cantidad, lugar)) {
            return;
        }
        for (int i = 0; i < cantidad; i++) {
            JsonNode punto = lista.get(i);
            List<Object> aqui = con(lugar, i);
            if (!objeto(punto, campos, aqui)) {
                continue;
            }
            for (String eje : List.of("x", "y", "z")) {
                JsonNode valor = punto.get(eje);
                if (valor != null && !esNumeroFinito(valor)) {
                    error(con(aqui, eje), "Debe ser un número finito.", "number");
                }
            }
            if (campos == CAMPOS_PUNTO_POSTURA) {
                for (String campo : List.of("visibility", "presence")) {
                    JsonNode valor = punto.get(campo);
                    if (valor != null && !valor.isNull()) {
                        confianza(valor, con(aqui, campo));
                    }
                }
            }
        }
    }

    private void confianza(JsonNode valor, List<Object> lugar) {
        if (valor != null && !(esNumeroFinito(valor) && valor.doubleValue() >= 0 && valor.doubleValue() <= 1)) {
            error(lugar, "Debe ser un número entre 0 y 1.", "confidence");
        }
    }

    private static boolean esNumeroFinito(JsonNode valor) {
        return valor.isNumber() && Double.isFinite(valor.doubleValue());
    }

    private void literal(JsonNode objeto, String campo, String esperado) {
        JsonNode valor = objeto.get(campo);
        if (valor != null && !(valor.isString() && valor.stringValue().equals(esperado))) {
            error(List.of(campo), "Debe ser \"" + esperado + "\".", "literal");
        }
    }

    private boolean lista(JsonNode nodo, int minimo, int maximo, List<Object> lugar) {
        if (nodo.isArray() && nodo.size() >= minimo && nodo.size() <= maximo) {
            return true;
        }
        error(lugar, minimo == maximo ? "Debe ser una lista de " + maximo + " elementos."
                : "Debe ser una lista de " + minimo + " a " + maximo + " elementos.", "list_length");
        return false;
    }

    /** Exige todos los campos del contrato y ninguno más. */
    private boolean objeto(JsonNode nodo, Set<String> campos, List<Object> lugar) {
        if (!nodo.isObject()) {
            error(lugar, "Debe ser un objeto.", "object");
            return false;
        }
        for (String campo : campos) {
            if (!nodo.has(campo)) {
                error(con(lugar, campo), "Este campo es obligatorio.", "missing");
            }
        }
        if (nodo.size() > campos.size() || !campos.containsAll(nodo.propertyNames())) {
            error(lugar, "Contiene campos que no son del contrato.", "extra_forbidden");
        }
        return true;
    }

    private void error(List<Object> lugar, String mensaje, String codigo) {
        errores.add(new Detalle(lugar, mensaje, codigo));
    }

    private static List<Object> con(List<Object> lugar, Object... mas) {
        List<Object> completo = new ArrayList<>(lugar);
        completo.addAll(List.of(mas));
        return completo;
    }
}
