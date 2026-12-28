package ec.edu.uce.senalink.repository;

import ec.edu.uce.senalink.entity.RolUsuario;
import ec.edu.uce.senalink.entity.Usuario;
import ec.edu.uce.senalink.util.Desplazamiento;
import jakarta.persistence.LockModeType;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface UsuarioRepository extends JpaRepository<Usuario, Integer>, JpaSpecificationExecutor<Usuario> {

    /** Los filtros null no se aplican. El nombre se busca en minúsculas, en el nombre completo o el usuario. */
    default List<Usuario> filtrar(Boolean activo, RolUsuario rol, String nombre, int limite, long desplazamiento) {
        Specification<Usuario> condiciones = (raiz, consulta, cb) -> {
            List<Predicate> y = new ArrayList<>();
            if (activo != null) {
                y.add(cb.equal(raiz.get("activo"), activo));
            }
            if (rol != null) {
                y.add(cb.equal(raiz.get("rol"), rol));
            }
            if (nombre != null) {
                String patron = "%" + nombre + "%";
                y.add(cb.or(cb.like(cb.lower(raiz.get("nombreCompleto")), patron),
                        cb.like(raiz.get("usuario"), patron)));
            }
            return cb.and(y.toArray(Predicate[]::new));
        };
        return findAll(condiciones, new Desplazamiento(limite, desplazamiento, Sort.by("id"))).getContent();
    }

    /** Bloquea la fila: si llegan dos intentos a la vez, el contador de fallos no se pierde. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from Usuario u where u.usuario = :usuario")
    Optional<Usuario> buscarBloqueando(String usuario);

    /** Bloquea a los administradores: dos cambios simultáneos no pueden dejar el sistema sin ninguno. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from Usuario u where u.rol = :rol and u.activo = true")
    List<Usuario> activosConRolBloqueando(RolUsuario rol);
}
