package ec.edu.uce.senalink.dto;

import ec.edu.uce.senalink.dto.Catalogo.RecursoOut;
import ec.edu.uce.senalink.entity.Expresion;
import ec.edu.uce.senalink.util.Textos;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Set;

/** Entradas y salidas de la conversación (RF-05, RF-09). */
public final class Comunicacion {
    private Comunicacion() {
    }

    /** RF-07: mensaje de 1 a 200 caracteres. No se guarda ni se registra. */
    public record RespuestaVisualIn(
            @NotNull(message = Mensajes.OBLIGATORIO) @ConLetrasONumeros(message = "Escriba un mensaje de hasta 200 caracteres")
            @Size(max = 200, message = Mensajes.MAXIMO) String texto) {
        public RespuestaVisualIn {
            texto = Textos.soloVisibles(texto);
        }

        @Override
        public String toString() {
            return "RespuestaVisualIn[]";
        }
    }

    public record ExpresionResueltaOut(Integer id, String codigo, String texto, String categoria, RecursoOut recurso) {
        public static ExpresionResueltaOut de(Expresion e) {
            return new ExpresionResueltaOut(e.getId(), e.getCodigo(), e.getTexto(), e.getCategoria(),
                    RecursoOut.de(e.getRecurso()));
        }
    }

    /** "tipo" es "letra" o "espacio". */
    public record ElementoDeletreo(String tipo, String letra, Integer recursoId, String recursoUrl) {
        public static final ElementoDeletreo ESPACIO = new ElementoDeletreo("espacio", null, null, null);
    }

    /**
     * enCatalogo: al menos una parte del mensaje coincide con el catálogo.
     * coberturaCompleta: coincide todo el mensaje.
     */
    public record RespuestaVisualOut(boolean enCatalogo, boolean coberturaCompleta,
                                     List<ExpresionResueltaOut> expresiones, String textoNoCubierto,
                                     List<ElementoDeletreo> deletreo, Set<String> letrasSinRecurso) {
    }
}
