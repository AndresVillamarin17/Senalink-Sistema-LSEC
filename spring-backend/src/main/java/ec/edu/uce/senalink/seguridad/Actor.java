package ec.edu.uce.senalink.seguridad;

import ec.edu.uce.senalink.entity.RolUsuario;
import java.util.UUID;

/** Quién hace la petición, ya autenticado. */
public record Actor(Integer usuarioId, RolUsuario rol, UUID sesionId, String ip) {
}
