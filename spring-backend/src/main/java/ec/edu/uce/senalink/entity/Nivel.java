package ec.edu.uce.senalink.entity;

import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Arrays;

/** Nivel de un registro de actividad (RNF-07). */
public enum Nivel {
    INFO("info"), ADVERTENCIA("advertencia"), ERROR("error");

    private final String valor;

    Nivel(String valor) {
        this.valor = valor;
    }

    /** Valor que se guarda en la base y viaja en el JSON. */
    @JsonValue
    public String valor() {
        return valor;
    }

    public static Nivel desde(String valor) {
        return Arrays.stream(values()).filter(v -> v.valor.equals(valor)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Valor no permitido"));
    }
}
