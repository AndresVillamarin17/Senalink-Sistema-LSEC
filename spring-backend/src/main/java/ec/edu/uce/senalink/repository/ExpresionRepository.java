package ec.edu.uce.senalink.repository;

import ec.edu.uce.senalink.entity.Expresion;
import ec.edu.uce.senalink.entity.MuestraEntrenamiento;
import ec.edu.uce.senalink.util.Desplazamiento;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

public interface ExpresionRepository extends JpaRepository<Expresion, Integer>, JpaSpecificationExecutor<Expresion> {

    @Override
    @EntityGraph(attributePaths = "recurso")
    Page<Expresion> findAll(Specification<Expresion> filtro, Pageable pagina);

    /** Los filtros null no se aplican. */
    default List<Expresion> filtrar(Boolean activa, String categoria, String textoNormalizado, int limite,
                                    long desplazamiento) {
        Specification<Expresion> condiciones = (raiz, consulta, cb) -> {
            List<Predicate> y = new ArrayList<>();
            if (activa != null) {
                y.add(cb.equal(raiz.get("activa"), activa));
            }
            if (categoria != null) {
                y.add(cb.equal(raiz.get("categoria"), categoria));
            }
            if (textoNormalizado != null) {
                y.add(cb.like(raiz.get("textoNormalizado"), "%" + textoNormalizado + "%"));
            }
            return cb.and(y.toArray(Predicate[]::new));
        };
        return findAll(condiciones, new Desplazamiento(limite, desplazamiento, Sort.by("id"))).getContent();
    }

    @EntityGraph(attributePaths = "recurso")
    List<Expresion> findByActivaTrueOrderById();

    @EntityGraph(attributePaths = "recurso")
    Optional<Expresion> findByCodigoAndActivaTrue(String codigo);

    Optional<Expresion> findByCodigo(String codigo);

    Optional<Expresion> findByTextoNormalizado(String textoNormalizado);

    long countByActivaTrue();

    /** Candado hasta el fin de la transacción: dos administradores a la vez no superan el máximo de activas. */
    @Query(value = "select 1 from pg_advisory_xact_lock(7001)", nativeQuery = true)
    Integer bloquearCatalogo();

    interface Conteo {
        String getCodigo();

        long getMuestras();
    }

    @Query("""
            select e.codigo as codigo, count(m.id) as muestras
            from Expresion e left join MuestraEntrenamiento m on m.expresionId = e.id
            group by e.codigo order by e.codigo""")
    List<Conteo> contarMuestras();
}
