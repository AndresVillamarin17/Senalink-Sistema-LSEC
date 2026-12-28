package ec.edu.uce.senalink.util;

import ec.edu.uce.senalink.entity.TipoRecurso;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;

/** Reconoce los archivos por su contenido real, no por la extensión ni por lo que declare el cliente. */
public enum Formatos {
    MP4("video/mp4", ".mp4", TipoRecurso.VIDEO),
    WEBM("video/webm", ".webm", TipoRecurso.VIDEO),
    GIF("image/gif", ".gif", TipoRecurso.ANIMACION),
    WEBP("image/webp", ".webp", TipoRecurso.ANIMACION),
    PNG("image/png", ".png", TipoRecurso.IMAGEN),
    JPEG("image/jpeg", ".jpg", TipoRecurso.IMAGEN);

    /** RF-10: una expresión es un video o una animación; una letra admite además imágenes. */
    public static final Set<Formatos> PARA_EXPRESION = EnumSet.of(MP4, WEBM, GIF, WEBP);
    public static final Set<Formatos> PARA_LETRA = EnumSet.allOf(Formatos.class);

    public final String mime;
    public final String extension;
    public final TipoRecurso tipo;

    Formatos(String mime, String extension, TipoRecurso tipo) {
        this.mime = mime;
        this.extension = extension;
        this.tipo = tipo;
    }

    public static Optional<Formatos> detectar(byte[] d) {
        if (tiene(d, 0, "\u0089PNG\r\n\u001a\n")) {
            return Optional.of(PNG);
        }
        if (tiene(d, 0, "GIF87a") || tiene(d, 0, "GIF89a")) {
            return Optional.of(GIF);
        }
        if (tiene(d, 0, "RIFF") && tiene(d, 8, "WEBP")) {
            return Optional.of(WEBP);
        }
        if (tiene(d, 0, "\u00ff\u00d8\u00ff")) {
            return Optional.of(JPEG);
        }
        if (tiene(d, 4, "ftyp")) {
            return Optional.of(MP4);
        }
        if (tiene(d, 0, "\u001a\u0045\u00df\u00a3")) {
            return Optional.of(WEBM);
        }
        return Optional.empty();
    }

    private static boolean tiene(byte[] datos, int inicio, String firma) {
        byte[] esperado = firma.getBytes(StandardCharsets.ISO_8859_1);
        int fin = inicio + esperado.length;
        return datos.length >= fin && Arrays.equals(datos, inicio, fin, esperado, 0, esperado.length);
    }
}
