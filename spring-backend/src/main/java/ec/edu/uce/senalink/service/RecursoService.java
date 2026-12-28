package ec.edu.uce.senalink.service;

import ec.edu.uce.senalink.config.SenalinkProperties;
import ec.edu.uce.senalink.entity.Accion;
import ec.edu.uce.senalink.entity.Nivel;
import ec.edu.uce.senalink.entity.RecursoVisual;
import ec.edu.uce.senalink.error.ApiException;
import ec.edu.uce.senalink.repository.AlmacenArchivos;
import ec.edu.uce.senalink.repository.RecursoVisualRepository;
import ec.edu.uce.senalink.seguridad.Actor;
import ec.edu.uce.senalink.util.Formatos;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/** Recursos visuales (RF-10): el archivo va a disco y sus datos a la base. */
@Service
public class RecursoService {
    private final RecursoVisualRepository recursos;
    private final AuditoriaService auditoria;
    private final SenalinkProperties propiedades;
    private final AlmacenArchivos almacen;

    public RecursoService(RecursoVisualRepository recursos, AuditoriaService auditoria,
                          SenalinkProperties propiedades, AlmacenArchivos almacen) {
        this.recursos = recursos;
        this.auditoria = auditoria;
        this.propiedades = propiedades;
        this.almacen = almacen;
    }

    /** Se usa dentro de la transacción de quien llama: si esta falla, el archivo se borra. */
    @Transactional
    public RecursoVisual guardar(MultipartFile archivo, Set<Formatos> permitidos, Actor actor) {
        if (archivo.isEmpty()) {
            throw ApiException.noValido("El archivo está vacío");
        }
        if (archivo.getSize() > propiedades.maxRecursoBytes()) {
            throw new ApiException(HttpStatus.CONTENT_TOO_LARGE,
                    "El archivo supera el máximo de " + propiedades.maxRecursoMb() + " MB");
        }
        byte[] datos = leer(archivo);
        Formatos formato = Formatos.detectar(datos).filter(permitidos::contains)
                .orElseThrow(() -> new ApiException(HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                        "Formato no permitido. Formatos válidos: " + permitidos.stream()
                                .map(f -> f.extension).sorted().collect(Collectors.joining(", "))));

        String sha = sha256(datos);
        RecursoVisual recurso = new RecursoVisual();
        recurso.setTipo(formato.tipo);
        recurso.setNombreOriginal(nombreSeguro(archivo.getOriginalFilename()));
        recurso.setRuta(almacen.guardar(datos, sha, formato.extension));
        recurso.setMimeType(formato.mime);
        recurso.setTamanoBytes(datos.length);
        recurso.setSha256(sha);
        recurso.setCreadoPorId(actor.usuarioId());
        return recursos.saveAndFlush(recurso);
    }

    public record Archivo(Path ruta, String mimeType) {
    }

    public Archivo abrir(Integer id, Actor actor) {
        RecursoVisual recurso = recursos.findById(id)
                .orElseThrow(() -> ApiException.noEncontrado("Recurso no encontrado"));
        Path ruta = almacen.buscar(recurso.getRuta()).orElseThrow(() -> {
            auditoria.registrar(Evento.de(Accion.ERROR_RECURSO).actor(actor).nivel(Nivel.ERROR)
                    .entidad("recurso_visual", id));
            return ApiException.noEncontrado("El archivo del recurso no está disponible");
        });
        return new Archivo(ruta, recurso.getMimeType());
    }

    private static byte[] leer(MultipartFile archivo) {
        try {
            return archivo.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String sha256(byte[] datos) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(datos));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Solo el nombre, sin carpetas, y de hasta 255 caracteres. */
    static String nombreSeguro(String original) {
        String nombre = original == null ? "" : original.replaceAll(".*[/\\\\]", "").strip();
        if (nombre.isEmpty()) {
            return "archivo";
        }
        return nombre.length() > 255 ? nombre.substring(0, 255) : nombre;
    }
}
