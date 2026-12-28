package ec.edu.uce.senalink.controller;

import ec.edu.uce.senalink.seguridad.Publico;
import ec.edu.uce.senalink.service.EstadoService;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Indica si la API y la base de datos responden. */
@RestController
@RequestMapping("/health")
public class EstadoController {
    private final EstadoService servicio;

    public EstadoController(EstadoService servicio) {
        this.servicio = servicio;
    }

    @Publico
    @GetMapping
    public Map<String, String> estado() {
        servicio.comprobar();
        return Map.of("estado", "ok");
    }
}
