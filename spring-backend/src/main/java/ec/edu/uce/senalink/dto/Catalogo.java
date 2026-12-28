package ec.edu.uce.senalink.dto;

import ec.edu.uce.senalink.entity.EstadoModelo;
import ec.edu.uce.senalink.entity.Expresion;
import ec.edu.uce.senalink.entity.RecursoVisual;
import ec.edu.uce.senalink.entity.TipoRecurso;
import ec.edu.uce.senalink.util.Textos;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/** Entradas y salidas del catálogo, el alfabeto manual y el modelo (RF-10). */
public final class Catalogo {
    private Catalogo() {
    }

    public record ExpresionCrear(
            @NotNull(message = Mensajes.OBLIGATORIO) @Pattern(regexp = "[A-Z0-9_-]{2,50}",
                    message = "El código usa 2 a 50 letras, números, guion o guion bajo") String codigo,
            @NotNull(message = Mensajes.OBLIGATORIO) @ConLetrasONumeros @Size(max = 100, message = Mensajes.MAXIMO) String texto,
            @NotNull(message = Mensajes.OBLIGATORIO) @Size(min = 2, message = Mensajes.MINIMO) @Size(max = 50, message = Mensajes.MAXIMO)
            String categoria) {
        public ExpresionCrear {
            codigo = Textos.mayusculas(codigo);
            texto = Textos.unirEspacios(texto);
            categoria = Textos.minusculas(Textos.unirEspacios(categoria));
        }
    }

    /** Los campos que no se envían no cambian. */
    public record ExpresionEditar(
            @ConLetrasONumeros @Size(max = 100, message = Mensajes.MAXIMO) String texto,
            @Size(min = 2, message = Mensajes.MINIMO) @Size(max = 50, message = Mensajes.MAXIMO) String categoria) {
        public ExpresionEditar {
            texto = Textos.unirEspacios(texto);
            categoria = Textos.minusculas(Textos.unirEspacios(categoria));
        }
    }

    public record EstadoExpresionIn(@NotNull(message = Mensajes.OBLIGATORIO) Boolean activa) {
    }

    /** Secuencia de vectores de números. CatalogoService revisa su forma según la configuración. */
    public record MuestraCrear(@NotNull(message = Mensajes.OBLIGATORIO) List<List<Double>> secuencia) {
    }

    public record RecursoOut(Integer id, TipoRecurso tipo, String nombreOriginal, String mimeType, int tamanoBytes,
                             String url) {
        public static RecursoOut de(RecursoVisual r) {
            return new RecursoOut(r.getId(), r.getTipo(), r.getNombreOriginal(), r.getMimeType(), r.getTamanoBytes(),
                    urlDe(r));
        }

        public static String urlDe(RecursoVisual r) {
            return "/api/recursos/" + r.getId() + "/archivo";
        }
    }

    public record ExpresionOut(Integer id, String codigo, String texto, String categoria, boolean activa,
                               RecursoOut recurso, Instant creadoEn, Instant actualizadoEn) {
        public static ExpresionOut de(Expresion e) {
            return new ExpresionOut(e.getId(), e.getCodigo(), e.getTexto(), e.getCategoria(), e.isActiva(),
                    RecursoOut.de(e.getRecurso()), e.getCreadoEn(), e.getActualizadoEn());
        }
    }

    public record MuestraOut(Integer id, Integer expresionId, int numFotogramas, Instant creadoEn) {
    }

    public record LetraOut(String letra, RecursoOut recurso) {
    }

    public record AlfabetoOut(boolean completo, List<String> letrasFaltantes, List<LetraOut> letras) {
    }

    public record EstadoModeloOut(boolean pendienteEntrenamiento, int version, Instant ultimaModificacionCatalogo,
                                  Instant ultimoEntrenamiento) {
        public static EstadoModeloOut de(EstadoModelo m) {
            return new EstadoModeloOut(m.isPendienteEntrenamiento(), m.getVersion(),
                    m.getUltimaModificacionCatalogo(), m.getUltimoEntrenamiento());
        }
    }

    public record ResumenOut(long activas, long inactivas, int maximoActivas, int minimoActivas, boolean cumpleMinimo,
                             Map<String, Long> muestrasPorExpresion, EstadoModeloOut modelo) {
    }
}
