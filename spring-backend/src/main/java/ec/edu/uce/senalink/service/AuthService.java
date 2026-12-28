package ec.edu.uce.senalink.service;

import ec.edu.uce.senalink.config.SenalinkProperties;
import ec.edu.uce.senalink.dto.Usuarios.LoginIn;
import ec.edu.uce.senalink.dto.Usuarios.TokenOut;
import ec.edu.uce.senalink.dto.Usuarios.UsuarioOut;
import ec.edu.uce.senalink.entity.Accion;
import ec.edu.uce.senalink.entity.Nivel;
import ec.edu.uce.senalink.entity.Sesion;
import ec.edu.uce.senalink.entity.Usuario;
import ec.edu.uce.senalink.error.ApiException;
import ec.edu.uce.senalink.repository.SesionRepository;
import ec.edu.uce.senalink.repository.UsuarioRepository;
import ec.edu.uce.senalink.seguridad.Actor;
import ec.edu.uce.senalink.seguridad.Claves;
import ec.edu.uce.senalink.seguridad.Tokens;
import ec.edu.uce.senalink.util.Reloj;
import ec.edu.uce.senalink.util.Textos;
import java.time.Duration;
import java.time.Instant;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Inicio, comprobación y cierre de sesión (RF-01). */
@Service
public class AuthService {
    private static final String CREDENCIALES = "Usuario o contraseña incorrectos";   // sin decir cuál de los dos falló
    private static final Pattern PARECE_USUARIO = Pattern.compile("[\\w.@+-]{3,150}", Pattern.UNICODE_CHARACTER_CLASS);

    private final UsuarioRepository usuarios;
    private final SesionRepository sesiones;
    private final AuditoriaService auditoria;
    private final Claves claves;
    private final Tokens tokens;
    private final SenalinkProperties propiedades;

    public AuthService(UsuarioRepository usuarios, SesionRepository sesiones, AuditoriaService auditoria,
                       Claves claves, Tokens tokens, SenalinkProperties propiedades) {
        this.usuarios = usuarios;
        this.sesiones = sesiones;
        this.auditoria = auditoria;
        this.claves = claves;
        this.tokens = tokens;
        this.propiedades = propiedades;
    }

    /** noRollbackFor: el intento fallido y el contador se guardan aunque se responda con error. */
    @Transactional(noRollbackFor = ApiException.class)
    public TokenOut iniciarSesion(LoginIn datos, String ip) {
        Instant ahora = Reloj.ahora();
        String nombre = Textos.minusculas(datos.usuario());
        Usuario usuario = usuarios.buscarBloqueando(nombre).orElse(null);

        if (usuario == null) {
            claves.compararConRelleno(datos.password());
            boolean valido = PARECE_USUARIO.matcher(nombre).matches();
            auditoria.registrar(Evento.de(Accion.INICIO_SESION_FALLIDO).nivel(Nivel.ADVERTENCIA).ip(ip)
                    .usuarioTexto(valido ? nombre : "(formato no válido)")
                    .detalle("motivo", "usuario_inexistente"));
            throw ApiException.noAutenticado(CREDENCIALES);
        }

        if (usuario.getBloqueadoHasta() != null && usuario.getBloqueadoHasta().isAfter(ahora)) {
            long minutos = Duration.between(ahora, usuario.getBloqueadoHasta()).toMinutes() + 1;
            auditoria.registrar(Evento.de(Accion.INICIO_SESION_BLOQUEADO).usuario(usuario.getId())
                    .nivel(Nivel.ADVERTENCIA).ip(ip));
            throw new ApiException(HttpStatus.LOCKED,
                    "Cuenta bloqueada temporalmente. Intente de nuevo en " + minutos + " minuto(s).");
        }

        if (!claves.coincide(datos.password(), usuario.getPasswordHash())) {
            contarFallo(usuario, ahora, ip);
            throw ApiException.noAutenticado(CREDENCIALES);
        }

        if (!usuario.isActivo()) {
            auditoria.registrar(Evento.de(Accion.INICIO_SESION_FALLIDO).usuario(usuario.getId())
                    .nivel(Nivel.ADVERTENCIA).ip(ip).detalle("motivo", "cuenta_inactiva"));
            throw ApiException.noAutenticado(CREDENCIALES);
        }

        usuario.setIntentosFallidos(0);
        usuario.setBloqueadoHasta(null);
        usuario.setUltimoAcceso(ahora);
        Sesion sesion = new Sesion();
        sesion.setUsuarioId(usuario.getId());
        sesion.setIp(ip);
        sesion.setCreadaEn(ahora);
        sesion.setUltimaActividad(ahora);
        sesiones.save(sesion);
        auditoria.registrar(Evento.de(Accion.INICIO_SESION_OK).usuario(usuario.getId()).ip(ip)
                .detalle("sesion", sesion.getId().toString()));
        return new TokenOut(tokens.crear(usuario.getId(), sesion.getId()), "bearer",
                propiedades.inactividadMinutos(), UsuarioOut.de(usuario));
    }

    private void contarFallo(Usuario usuario, Instant ahora, String ip) {
        int intentos = usuario.getIntentosFallidos() + 1;
        usuario.setIntentosFallidos(intentos);
        auditoria.registrar(Evento.de(Accion.INICIO_SESION_FALLIDO).usuario(usuario.getId())
                .nivel(Nivel.ADVERTENCIA).ip(ip)
                .detalle("motivo", "contrasena_incorrecta").detalle("intentos", intentos));
        if (intentos >= propiedades.maxIntentosFallidos()) {
            usuario.setBloqueadoHasta(ahora.plus(Duration.ofMinutes(propiedades.bloqueoMinutos())));
            usuario.setIntentosFallidos(0);
            auditoria.registrar(Evento.de(Accion.CUENTA_BLOQUEADA).usuario(usuario.getId())
                    .nivel(Nivel.ADVERTENCIA).ip(ip).detalle("minutos", propiedades.bloqueoMinutos()));
        }
    }

    /** Valida el token y su sesión, y renueva la actividad. */
    @Transactional(noRollbackFor = ApiException.class)
    public Actor autenticar(String token, String ip) {
        Tokens.Datos datos = tokens.leer(token)
                .orElseThrow(() -> ApiException.noAutenticado("Token no válido o vencido"));
        Sesion sesion = sesiones.findById(datos.sesionId())
                .filter(s -> s.getCerradaEn() == null && s.getUsuarioId().equals(datos.usuarioId()))
                .orElseThrow(() -> ApiException.noAutenticado("Sesión cerrada"));
        Usuario usuario = usuarios.findById(sesion.getUsuarioId()).filter(Usuario::isActivo)
                .orElseThrow(() -> ApiException.noAutenticado("Cuenta desactivada"));

        Instant ahora = Reloj.ahora();
        Duration limite = Duration.ofMinutes(propiedades.inactividadMinutos());
        if (Duration.between(sesion.getUltimaActividad(), ahora).compareTo(limite) > 0) {
            sesion.setCerradaEn(ahora);
            auditoria.registrar(Evento.de(Accion.SESION_EXPIRADA).usuario(usuario.getId()).ip(ip));
            throw ApiException.noAutenticado("Sesión cerrada por inactividad");
        }
        sesion.setUltimaActividad(ahora);
        return new Actor(usuario.getId(), usuario.getRol(), sesion.getId(), ip);
    }

    @Transactional
    public void cerrarSesion(Actor actor) {
        sesiones.findById(actor.sesionId()).ifPresent(s -> s.setCerradaEn(Reloj.ahora()));
        auditoria.registrar(Evento.de(Accion.CIERRE_SESION).actor(actor)
                .detalle("sesion", actor.sesionId().toString()));
    }
}
