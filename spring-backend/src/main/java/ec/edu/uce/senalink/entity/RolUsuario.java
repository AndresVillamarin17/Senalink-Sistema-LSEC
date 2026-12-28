package ec.edu.uce.senalink.entity;

import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Arrays;

/** Roles del sistema (RF-11). */
public enum RolUsuario {
    PERSONAL("personal"), ADMINISTRADOR("administrador");

    private final String valor;

    RolUsuario(String valor) {
        this.valor = valor;
    }

    /** Valor que se guarda en la base y viaja en el JSON. */
    @JsonValue
    public String valor() {
        return valor;
    }

    public static RolUsuario desde(String valor) {
        return Arrays.stream(values()).filter(v -> v.valor.equals(valor)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Valor no permitido"));
    }
}
