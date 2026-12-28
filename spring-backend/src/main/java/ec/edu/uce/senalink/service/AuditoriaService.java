package ec.edu.uce.senalink.service;

import ec.edu.uce.senalink.dto.Registros.ErrorReconocimientoIn;
import ec.edu.uce.senalink.dto.Registros.Filtro;
import ec.edu.uce.senalink.dto.Registros.RegistroOut;
import ec.edu.uce.senalink.dto.Registros.RegistrosPagina;
import ec.edu.uce.senalink.entity.Accion;
import ec.edu.uce.senalink.entity.Nivel;
import ec.edu.uce.senalink.entity.RegistroActividad;
import ec.edu.uce.senalink.repository.RegistroActividadRepository;
import ec.edu.uce.senalink.seguridad.Actor;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Registro de actividad (RNF-07): quién hizo qué y cuándo.
 * Nunca guarda imágenes, audio, mensajes de pacientes ni contraseñas.
 */
@Service
public class AuditoriaService {
    /** Si por error alguien intenta guardar uno de estos datos en el detalle, se descarta. */
    private static final Set<String> CLAVES_PROHIBIDAS = Set.of("password", "contrasena", "nueva_contrasena", "clave",
            "token", "mensaje", "texto_mensaje", "imagen", "audio", "video", "secuencia", "fotogramas");

    private final RegistroActividadRepository registros;

    public AuditoriaService(RegistroActividadRepository registros) {
        this.registros = registros;
    }

    /** Se suma a la transacción abierta; si no hay ninguna, guarda el registro de inmediato. */
    @Transactional
    public void registrar(Evento evento) {
        RegistroActividad fila = new RegistroActividad();
        fila.setAccion(evento.accion.valor());
        fila.setNivel(evento.nivel.valor());
        fila.setUsuarioId(evento.usuarioId);
        fila.setUsuarioTexto(evento.usuarioTexto);
        fila.setEntidad(evento.entidad);
        fila.setEntidadId(evento.entidadId);
        fila.setDetalle(limpiar(evento.detalle));
        fila.setIp(evento.ip);
        registros.save(fila);
    }

    /** RF-04: guarda la fecha, la sesión y el tipo de error de reconocimiento que informa la interfaz. */
    @Transactional
    public void registrarErrorReconocimiento(ErrorReconocimientoIn datos, Actor actor) {
        registrar(Evento.de(Accion.ERROR_RECONOCIMIENTO).actor(actor).nivel(Nivel.ADVERTENCIA)
                .detalle("tipo", datos.tipo())
                .detalle("sesion", actor.sesionId().toString())
                .detalle("intentos_seguidos", datos.intentosSeguidos()));
    }

    static Map<String, Object> limpiar(Map<String, Object> detalle) {
        if (detalle.isEmpty()) {
            return null;
        }
        Map<String, Object> limpio = new LinkedHashMap<>(detalle);
        limpio.keySet().removeIf(clave -> CLAVES_PROHIBIDAS.contains(clave.toLowerCase(Locale.ROOT)));
        return limpio;
    }

    @Transactional(readOnly = true)
    public RegistrosPagina consultar(Filtro filtro, int limite, long desplazamiento) {
        String accion = filtro.accion() == null || filtro.accion().isEmpty() ? null : filtro.accion();
        Page<RegistroActividad> pagina = registros.filtrar(accion, filtro.nivel(), filtro.usuarioId(),
                filtro.desde(), filtro.hasta(), limite, desplazamiento);
        return new RegistrosPagina(pagina.getTotalElements(), limite, desplazamiento,
                pagina.map(RegistroOut::de).getContent());
    }
}
