package ec.edu.uce.senalink.service;

import ec.edu.uce.senalink.repository.EstadoModeloRepository;
import org.springframework.stereotype.Service;

/** Comprueba que el sistema puede atender peticiones. */
@Service
public class EstadoService {
    private final EstadoModeloRepository modelo;

    public EstadoService(EstadoModeloRepository modelo) {
        this.modelo = modelo;
    }

    /** Hace una consulta mínima; lanza una excepción si la base de datos no responde. */
    public void comprobar() {
        modelo.count();
    }
}
