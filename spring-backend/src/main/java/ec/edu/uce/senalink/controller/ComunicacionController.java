package ec.edu.uce.senalink.controller;

import ec.edu.uce.senalink.dto.Comunicacion.ExpresionResueltaOut;
import ec.edu.uce.senalink.dto.Comunicacion.RespuestaVisualIn;
import ec.edu.uce.senalink.dto.Comunicacion.RespuestaVisualOut;
import ec.edu.uce.senalink.entity.RolUsuario;
import ec.edu.uce.senalink.seguridad.Actor;
import ec.edu.uce.senalink.seguridad.Roles;
import ec.edu.uce.senalink.service.ComunicacionService;
import ec.edu.uce.senalink.service.RecursoService;
import jakarta.validation.Valid;
import java.time.Duration;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Conversación (RF-05, RF-09) para el personal y el administrador. */
@RestController
@RequestMapping("/api")
@Roles({RolUsuario.PERSONAL, RolUsuario.ADMINISTRADOR})
public class ComunicacionController {
    private final ComunicacionService comunicacion;
    private final RecursoService recursos;

    public ComunicacionController(ComunicacionService comunicacion, RecursoService recursos) {
        this.comunicacion = comunicacion;
        this.recursos = recursos;
    }

    @GetMapping("/comunicacion/expresiones/{codigo}")
    public ExpresionResueltaOut porCodigo(@PathVariable String codigo) {
        return comunicacion.porCodigo(codigo);
    }

    /** Es POST para que el mensaje no viaje en la URL. */
    @PostMapping("/comunicacion/respuesta-visual")
    public RespuestaVisualOut respuestaVisual(@Valid @RequestBody RespuestaVisualIn datos) {
        return comunicacion.respuestaVisual(datos.texto());
    }

    @GetMapping("/recursos/{id}/archivo")
    public ResponseEntity<Resource> archivo(@PathVariable Integer id, Actor actor) {
        RecursoService.Archivo archivo = recursos.abrir(id, actor);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(archivo.mimeType()))
                .cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePrivate())
                .header("X-Content-Type-Options", "nosniff")
                .body(new FileSystemResource(archivo.ruta()));
    }
}
