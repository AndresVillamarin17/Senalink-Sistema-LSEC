package ec.edu.uce.senalink.dto;

import ec.edu.uce.senalink.entity.RolUsuario;
import ec.edu.uce.senalink.entity.Usuario;
import ec.edu.uce.senalink.util.Textos;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;

/** Entradas y salidas de acceso y usuarios (RF-01, RF-11). */
public final class Usuarios {
    private static final String FORMATO_USUARIO =
            "(?=.{1,150}$)(?:[a-z0-9][a-z0-9._-]{2,49}|[a-z0-9._%+-]+@[a-z0-9.-]+\\.[a-z]{2,})";
    private static final String ERROR_USUARIO =
            "Use un correo válido o un usuario de 3 a 50 caracteres (letras, números, . _ -)";

    private Usuarios() {
    }

    public record LoginIn(
            @NotNull(message = Mensajes.OBLIGATORIO) @Size(min = 1, message = Mensajes.MINIMO) @Size(max = 150, message = Mensajes.MAXIMO) String usuario,
            @NotNull(message = Mensajes.OBLIGATORIO) @Size(min = 1, message = Mensajes.MINIMO) @Size(max = 200, message = Mensajes.MAXIMO) String password) {
        @Override
        public String toString() {
            return "LoginIn[usuario=" + usuario + "]";
        }
    }

    public record UsuarioCrear(
            @NotNull(message = Mensajes.OBLIGATORIO) @Size(min = 3, message = Mensajes.MINIMO) @Size(max = 150, message = Mensajes.MAXIMO)
            String nombreCompleto,
            @NotNull(message = Mensajes.OBLIGATORIO) @Pattern(regexp = FORMATO_USUARIO, message = ERROR_USUARIO) String usuario,
            @NotNull(message = Mensajes.OBLIGATORIO) RolUsuario rol,
            @NotNull(message = Mensajes.OBLIGATORIO) @Contrasena String password) {
        public UsuarioCrear {
            nombreCompleto = Textos.unirEspacios(nombreCompleto);
            usuario = Textos.minusculas(usuario);
        }

        @Override
        public String toString() {
            return "UsuarioCrear[usuario=" + usuario + "]";
        }
    }

    /** Los campos que no se envían (o son null) no cambian. */
    public record UsuarioEditar(
            @Size(min = 3, message = Mensajes.MINIMO) @Size(max = 150, message = Mensajes.MAXIMO)
            String nombreCompleto,
            @Pattern(regexp = FORMATO_USUARIO, message = ERROR_USUARIO) String usuario,
            RolUsuario rol) {
        public UsuarioEditar {
            nombreCompleto = Textos.unirEspacios(nombreCompleto);
            usuario = Textos.minusculas(usuario);
        }
    }

    public record EstadoUsuarioIn(@NotNull(message = Mensajes.OBLIGATORIO) Boolean activo) {
    }

    public record RestablecerPasswordIn(@NotNull(message = Mensajes.OBLIGATORIO) @Contrasena String nuevaContrasena) {
        @Override
        public String toString() {
            return "RestablecerPasswordIn[]";
        }
    }

    public record UsuarioOut(Integer id, String nombreCompleto, String usuario, RolUsuario rol, boolean activo,
                             Instant ultimoAcceso, Instant creadoEn) {
        public static UsuarioOut de(Usuario u) {
            return new UsuarioOut(u.getId(), u.getNombreCompleto(), u.getUsuario(), u.getRol(), u.isActivo(),
                    u.getUltimoAcceso(), u.getCreadoEn());
        }
    }

    public record TokenOut(String accessToken, String tokenType, int inactividadMinutos, UsuarioOut usuario) {
    }
}
