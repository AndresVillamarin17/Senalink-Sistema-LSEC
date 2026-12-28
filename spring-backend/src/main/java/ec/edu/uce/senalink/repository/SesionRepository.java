package ec.edu.uce.senalink.repository;

import ec.edu.uce.senalink.entity.Sesion;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface SesionRepository extends JpaRepository<Sesion, UUID> {

    @Modifying
    @Query("update Sesion s set s.cerradaEn = :ahora where s.usuarioId = :usuarioId and s.cerradaEn is null")
    void cerrarTodas(Integer usuarioId, Instant ahora);
}
