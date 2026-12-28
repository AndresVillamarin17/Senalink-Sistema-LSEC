package ec.edu.uce.senalink.util;

import java.text.Normalizer;
import java.util.Locale;

/** Limpieza y normalización de texto (RF-09, RF-10). */
public final class Textos {
    private static final char MARCA_ENE = '\uE000';

    private Textos() {
    }

    /**
     * Minúsculas, sin tildes ni signos y con espacios simples. Conserva la ñ.
     * Ejemplo: "¿Me DUELE la cabeza?" pasa a ser "me duele la cabeza".
     */
    public static String normalizar(String texto) {
        String t = texto.replace('ñ', MARCA_ENE).replace('Ñ', MARCA_ENE);
        t = Normalizer.normalize(t, Normalizer.Form.NFD).replaceAll("\\p{Mn}+", "");
        t = t.toLowerCase(Locale.ROOT).replace(MARCA_ENE, 'ñ');
        return t.replaceAll("[^0-9a-zñ]+", " ").strip();
    }

    /** Quita los espacios de los extremos y deja uno solo entre palabras. */
    public static String unirEspacios(String texto) {
        return texto == null ? null : texto.replaceAll("(?U)\\s+", " ").strip();
    }

    public static String minusculas(String texto) {
        return texto == null ? null : texto.strip().toLowerCase(Locale.ROOT);
    }

    public static String mayusculas(String texto) {
        return texto == null ? null : texto.strip().toUpperCase(Locale.ROOT);
    }

    /** Descarta caracteres de control e invisibles; conserva saltos de línea y tabulaciones. */
    public static String soloVisibles(String texto) {
        if (texto == null) {
            return null;
        }
        StringBuilder salida = new StringBuilder();
        texto.codePoints().filter(Textos::esVisible).forEach(salida::appendCodePoint);
        return salida.toString().strip();
    }

    private static boolean esVisible(int c) {
        if (c == ' ' || c == '\n' || c == '\t') {
            return true;
        }
        return switch (Character.getType(c)) {
            case Character.CONTROL, Character.FORMAT, Character.SURROGATE, Character.PRIVATE_USE,
                 Character.UNASSIGNED, Character.SPACE_SEPARATOR, Character.LINE_SEPARATOR,
                 Character.PARAGRAPH_SEPARATOR -> false;
            default -> true;
        };
    }
}
