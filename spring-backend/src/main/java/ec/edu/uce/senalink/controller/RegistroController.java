package ec.edu.uce.senalink.controller;

import ec.edu.uce.senalink.dto.Mensajes;
import ec.edu.uce.senalink.dto.Registros.ErrorReconocimientoIn;
import ec.edu.uce.senalink.dto.Registros.Filtro;
import ec.edu.uce.senalink.dto.Registros.RegistrosPagina;
import ec.edu.uce.senalink.entity.Nivel;
import ec.edu.uce.senalink.entity.RolUsuario;
import ec.edu.uce.senalink.seguridad.Actor;
import ec.edu.uce.senalink.seguridad.Roles;
import ec.edu.uce.senalink.service.AuditoriaService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Registro de actividad (RNF-07). */
@RestController
@RequestMapping("/api/registros")
public class RegistroController {
    private final AuditoriaService auditoria;

    public RegistroController(AuditoriaService auditoria) {
        this.auditoria = auditoria;
    }

    @GetMapping
    @Roles(RolUsuario.ADMINISTRADOR)
    public RegistrosPagina consultar(
            @RequestParam(required = false) @Size(max = 50, message = Mensajes.MAXIMO) String accion,
            @RequestParam(required = false) Nivel nivel,
            @RequestParam(name = "usuario_id", required = false) Integer usuarioId,
            @RequestParam(required = false) Instant desde,
            @RequestParam(required = false) Instant hasta,
            @RequestParam(defaultValue = "50") @Min(value = 1, message = Mensajes.MAYOR_IGUAL)
            @Max(value = 200, message = Mensajes.MENOR_IGUAL) int limite,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = Mensajes.MAYOR_IGUAL) long desplazamiento) {
        return auditoria.consultar(new Filtro(accion, nivel, usuarioId, desde, hasta), limite, desplazamiento);
    }

    /** RF-04: guarda fecha, sesión y tipo de error. Nunca recibe video, imágenes ni puntos. */
    @PostMapping("/error-reconocimiento")
    @Roles({RolUsuario.PERSONAL, RolUsuario.ADMINISTRADOR})
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Boolean> errorReconocimiento(@Valid @RequestBody ErrorReconocimientoIn datos, Actor actor) {
        auditoria.registrarErrorReconocimiento(datos, actor);
        return Map.of("registrado", true);
    }
}
