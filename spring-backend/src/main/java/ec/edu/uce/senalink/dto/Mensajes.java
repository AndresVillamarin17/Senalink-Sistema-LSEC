package ec.edu.uce.senalink.dto;

/** Mensajes de validación comunes. */
public final class Mensajes {
    public static final String OBLIGATORIO = "Este campo es obligatorio";
    public static final String MINIMO = "Debe tener al menos {min} carácter(es)";
    public static final String MAXIMO = "No puede superar los {max} caracteres";
    public static final String MAYOR_IGUAL = "Debe ser mayor o igual a {value}";
    public static final String MENOR_IGUAL = "Debe ser menor o igual a {value}";

    private Mensajes() {
    }
}
