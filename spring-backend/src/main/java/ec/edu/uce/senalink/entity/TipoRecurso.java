package ec.edu.uce.senalink.entity;

import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Arrays;

/** Tipo de recurso visual (RF-10). */
public enum TipoRecurso {
    VIDEO("video"), ANIMACION("animacion"), IMAGEN("imagen");

    private final String valor;

    TipoRecurso(String valor) {
        this.valor = valor;
    }

    /** Valor que se guarda en la base y viaja en el JSON. */
    @JsonValue
    public String valor() {
        return valor;
    }

    public static TipoRecurso desde(String valor) {
        return Arrays.stream(values()).filter(v -> v.valor.equals(valor)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Valor no permitido"));
    }
}
