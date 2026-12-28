package ec.edu.uce.senalink.repository;

import ec.edu.uce.senalink.entity.LetraAlfabeto;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LetraAlfabetoRepository extends JpaRepository<LetraAlfabeto, String> {

    @Override
    @EntityGraph(attributePaths = "recurso")
    List<LetraAlfabeto> findAll();
}
