package ec.edu.uce.senalink.repository;

import ec.edu.uce.senalink.entity.Nivel;
import ec.edu.uce.senalink.entity.RegistroActividad;
import ec.edu.uce.senalink.util.Desplazamiento;
import jakarta.persistence.criteria.Predicate;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface RegistroActividadRepository
        extends JpaRepository<RegistroActividad, Long>, JpaSpecificationExecutor<RegistroActividad> {

    /** Del más reciente al más antiguo. Los filtros null no se aplican. */
    default Page<RegistroActividad> filtrar(String accion, Nivel nivel, Integer usuarioId, Instant desde, Instant hasta,
                                            int limite, long desplazamiento) {
        Specification<RegistroActividad> condiciones = (raiz, consulta, cb) -> {
            List<Predicate> y = new ArrayList<>();
            if (accion != null) {
                y.add(cb.equal(raiz.get("accion"), accion));
            }
            if (nivel != null) {
                y.add(cb.equal(raiz.get("nivel"), nivel.valor()));
            }
            if (usuarioId != null) {
                y.add(cb.equal(raiz.get("usuarioId"), usuarioId));
            }
            if (desde != null) {
                y.add(cb.greaterThanOrEqualTo(raiz.get("fecha"), desde));
            }
            if (hasta != null) {
                y.add(cb.lessThanOrEqualTo(raiz.get("fecha"), hasta));
            }
            return cb.and(y.toArray(Predicate[]::new));
        };
        return findAll(condiciones,
                new Desplazamiento(limite, desplazamiento, Sort.by(Sort.Direction.DESC, "fecha", "id")));
    }
}
