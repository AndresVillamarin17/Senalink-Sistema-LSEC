package ec.edu.uce.senalink.repository;

import ec.edu.uce.senalink.entity.EstadoModelo;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface EstadoModeloRepository extends JpaRepository<EstadoModelo, Integer> {

    @Modifying
    @Query("update EstadoModelo e set e.pendienteEntrenamiento = true, e.ultimaModificacionCatalogo = :ahora where e.id = 1")
    void marcarPendiente(Instant ahora);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from EstadoModelo e where e.id = 1")
    EstadoModelo obtenerBloqueando();
}
