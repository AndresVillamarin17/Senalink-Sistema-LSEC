package ec.edu.uce.senalink.repository;

import ec.edu.uce.senalink.entity.MuestraEntrenamiento;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MuestraEntrenamientoRepository extends JpaRepository<MuestraEntrenamiento, Integer> {

    interface Resumen {
        Integer getId();

        Integer getExpresionId();

        int getNumFotogramas();

        Instant getCreadoEn();
    }

    /** Lista las muestras sin traer de la base los números de cada secuencia. */
    List<Resumen> findByExpresionIdOrderById(Integer expresionId);
}
