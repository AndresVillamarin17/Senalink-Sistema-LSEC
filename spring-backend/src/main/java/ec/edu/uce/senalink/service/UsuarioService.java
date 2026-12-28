package ec.edu.uce.senalink.service;

import ec.edu.uce.senalink.dto.Usuarios.UsuarioCrear;
import ec.edu.uce.senalink.dto.Usuarios.UsuarioEditar;
import ec.edu.uce.senalink.dto.Usuarios.UsuarioOut;
import ec.edu.uce.senalink.entity.Accion;
import ec.edu.uce.senalink.entity.RolUsuario;
import ec.edu.uce.senalink.entity.Usuario;
import ec.edu.uce.senalink.error.ApiException;
import ec.edu.uce.senalink.repository.SesionRepository;
import ec.edu.uce.senalink.repository.UsuarioRepository;
import ec.edu.uce.senalink.seguridad.Actor;
import ec.edu.uce.senalink.seguridad.Claves;
import ec.edu.uce.senalink.util.Reloj;
import ec.edu.uce.senalink.util.Textos;
import java.util.ArrayList;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Gestión de cuentas (RF-11). Las cuentas no se eliminan: se desactivan. */
@Service
public class UsuarioService {
    private static final String DUPLICADO = "Ya existe un usuario con ese nombre de usuario o correo";

    private final UsuarioRepository usuarios;
    private final SesionRepository sesiones;
    private final AuditoriaService auditoria;
    private final Claves claves;

    public UsuarioService(UsuarioRepository usuarios, SesionRepository sesiones, AuditoriaService auditoria,
                          Claves claves) {
        this.usuarios = usuarios;
        this.sesiones = sesiones;
        this.auditoria = auditoria;
        this.claves = claves;
    }

    @Transactional(readOnly = true)
    public List<UsuarioOut> listar(Boolean activo, RolUsuario rol, String q, int limite, long desplazamiento) {
        String nombre = q == null ? null : Textos.minusculas(q);
        return usuarios.filtrar(activo, rol, nombre, limite, desplazamiento).stream().map(UsuarioOut::de).toList();
    }

    @Transactional(readOnly = true)
    public UsuarioOut obtener(Integer id) {
        return UsuarioOut.de(buscar(id));
    }

    @Transactional
    public UsuarioOut crear(UsuarioCrear datos, Actor actor) {
        Usuario usuario = new Usuario();
        usuario.setNombreCompleto(datos.nombreCompleto());
        usuario.setUsuario(datos.usuario());
        usuario.setRol(datos.rol());
        usuario.setPasswordHash(claves.cifrar(datos.password()));
        guardar(usuario);
        auditoria.registrar(evento(Accion.USUARIO_CREADO, usuario, actor).detalle("rol", datos.rol().valor()));
        return UsuarioOut.de(usuario);
    }

    @Transactional
    public UsuarioOut editar(Integer id, UsuarioEditar datos, Actor actor) {
        Usuario usuario = buscar(id);
        List<String> campos = new ArrayList<>();
        if (datos.nombreCompleto() != null) {
            usuario.setNombreCompleto(datos.nombreCompleto());
            campos.add("nombre_completo");
        }
        if (datos.rol() != null) {
            if (datos.rol() != RolUsuario.ADMINISTRADOR) {
                exigirOtroAdministrador(usuario);
            }
            usuario.setRol(datos.rol());
            campos.add("rol");
        }
        if (datos.usuario() != null) {
            usuario.setUsuario(datos.usuario());
            campos.add("usuario");
        }
        if (campos.isEmpty()) {
            throw ApiException.noValido("No hay cambios para guardar");
        }
        guardar(usuario);
        auditoria.registrar(evento(Accion.USUARIO_EDITADO, usuario, actor).detalle("campos", campos));
        return UsuarioOut.de(usuario);
    }

    @Transactional
    public UsuarioOut cambiarEstado(Integer id, boolean activo, Actor actor) {
        Usuario usuario = buscar(id);
        if (!activo) {
            if (usuario.getId().equals(actor.usuarioId())) {
                throw ApiException.conflicto("Un administrador no puede desactivarse a sí mismo");
            }
            exigirOtroAdministrador(usuario);
        }
        if (usuario.isActivo() != activo) {
            usuario.setActivo(activo);
            if (!activo) {
                sesiones.cerrarTodas(usuario.getId(), Reloj.ahora());
            }
            auditoria.registrar(evento(Accion.USUARIO_ESTADO, usuario, actor).detalle("activo", activo));
        }
        return UsuarioOut.de(usuario);
    }

    @Transactional
    public void restablecerContrasena(Integer id, String nueva, Actor actor) {
        Usuario usuario = buscar(id);
        usuario.setPasswordHash(claves.cifrar(nueva));
        usuario.setIntentosFallidos(0);
        usuario.setBloqueadoHasta(null);
        sesiones.cerrarTodas(usuario.getId(), Reloj.ahora());
        auditoria.registrar(evento(Accion.CONTRASENA_RESTABLECIDA, usuario, actor));
    }

    private Usuario buscar(Integer id) {
        return usuarios.findById(id).orElseThrow(() -> ApiException.noEncontrado("Usuario no encontrado"));
    }

    private void guardar(Usuario usuario) {
        try {
            usuarios.saveAndFlush(usuario);
        } catch (DataIntegrityViolationException e) {
            throw ApiException.conflicto(DUPLICADO);
        }
    }

    /** Si el usuario es un administrador activo, debe existir otro antes de quitarle el acceso o el rol. */
    private void exigirOtroAdministrador(Usuario usuario) {
        if (usuario.getRol() == RolUsuario.ADMINISTRADOR && usuario.isActivo()
                && usuarios.activosConRolBloqueando(RolUsuario.ADMINISTRADOR).stream()
                .allMatch(u -> u.getId().equals(usuario.getId()))) {
            throw ApiException.conflicto("El sistema debe tener al menos un administrador activo");
        }
    }

    private static Evento evento(Accion accion, Usuario usuario, Actor actor) {
        return Evento.de(accion).actor(actor).entidad("usuario", usuario.getId());
    }
}
