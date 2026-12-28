package ec.edu.uce.senalink.seguridad;

import ec.edu.uce.senalink.entity.Accion;
import ec.edu.uce.senalink.entity.Nivel;
import ec.edu.uce.senalink.error.ApiException;
import ec.edu.uce.senalink.service.AuditoriaService;
import ec.edu.uce.senalink.service.AuthService;
import ec.edu.uce.senalink.service.Evento;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/** Comprueba la sesión y el rol antes de leer el cuerpo de la petición (RF-01, RNF-05). */
@Component
public class ControlAccesoInterceptor implements HandlerInterceptor {
    static final String ATRIBUTO_ACTOR = Actor.class.getName();

    private final AuthService auth;
    private final AuditoriaService auditoria;

    public ControlAccesoInterceptor(AuthService auth, AuditoriaService auditoria) {
        this.auth = auth;
        this.auditoria = auditoria;
    }

    @Override
    public boolean preHandle(HttpServletRequest peticion, HttpServletResponse respuesta, Object manejador) {
        if (!(manejador instanceof HandlerMethod metodo) || peticion.getDispatcherType() != DispatcherType.REQUEST
                || metodo.hasMethodAnnotation(Publico.class)) {
            return true;
        }
        Actor actor = auth.autenticar(leerToken(peticion), peticion.getRemoteAddr());
        Roles roles = metodo.getMethodAnnotation(Roles.class);
        if (roles == null) {
            roles = metodo.getBeanType().getAnnotation(Roles.class);
        }
        if (roles != null && !List.of(roles.value()).contains(actor.rol())) {
            auditoria.registrar(Evento.de(Accion.ACCESO_DENEGADO).actor(actor).nivel(Nivel.ADVERTENCIA)
                    .detalle("ruta", peticion.getRequestURI())
                    .detalle("metodo", peticion.getMethod()));
            throw new ApiException(HttpStatus.FORBIDDEN, "No tiene permisos para esta operación");
        }
        peticion.setAttribute(ATRIBUTO_ACTOR, actor);
        return true;
    }

    private static String leerToken(HttpServletRequest peticion) {
        String cabecera = peticion.getHeader(HttpHeaders.AUTHORIZATION);
        if (cabecera == null || !cabecera.regionMatches(true, 0, "Bearer ", 0, 7)) {
            throw ApiException.noAutenticado("No autenticado");
        }
        return cabecera.substring(7).strip();
    }
}
