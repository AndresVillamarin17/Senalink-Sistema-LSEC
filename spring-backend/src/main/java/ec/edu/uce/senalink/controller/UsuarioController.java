package ec.edu.uce.senalink.controller;

import ec.edu.uce.senalink.dto.Mensajes;
import ec.edu.uce.senalink.dto.Usuarios.EstadoUsuarioIn;
import ec.edu.uce.senalink.dto.Usuarios.RestablecerPasswordIn;
import ec.edu.uce.senalink.dto.Usuarios.UsuarioCrear;
import ec.edu.uce.senalink.dto.Usuarios.UsuarioEditar;
import ec.edu.uce.senalink.dto.Usuarios.UsuarioOut;
import ec.edu.uce.senalink.entity.RolUsuario;
import ec.edu.uce.senalink.seguridad.Actor;
import ec.edu.uce.senalink.seguridad.Roles;
import ec.edu.uce.senalink.service.UsuarioService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Gestión de usuarios (RF-11), solo para el administrador. */
@RestController
@RequestMapping("/api/usuarios")
@Roles(RolUsuario.ADMINISTRADOR)
public class UsuarioController {
    private final UsuarioService usuarios;

    public UsuarioController(UsuarioService usuarios) {
        this.usuarios = usuarios;
    }

    @GetMapping
    public List<UsuarioOut> listar(
            @RequestParam(required = false) Boolean activo,
            @RequestParam(required = false) RolUsuario rol,
            @RequestParam(required = false) @Size(max = 100, message = Mensajes.MAXIMO) String q,
            @RequestParam(defaultValue = "50") @Min(value = 1, message = Mensajes.MAYOR_IGUAL)
            @Max(value = 200, message = Mensajes.MENOR_IGUAL) int limite,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = Mensajes.MAYOR_IGUAL) long desplazamiento) {
        return usuarios.listar(activo, rol, q, limite, desplazamiento);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UsuarioOut crear(@Valid @RequestBody UsuarioCrear datos, Actor actor) {
        return usuarios.crear(datos, actor);
    }

    @GetMapping("/{id}")
    public UsuarioOut consultar(@PathVariable Integer id) {
        return usuarios.obtener(id);
    }

    @PatchMapping("/{id}")
    public UsuarioOut editar(@PathVariable Integer id, @Valid @RequestBody UsuarioEditar datos, Actor actor) {
        return usuarios.editar(id, datos, actor);
    }

    @PatchMapping("/{id}/estado")
    public UsuarioOut cambiarEstado(@PathVariable Integer id, @Valid @RequestBody EstadoUsuarioIn datos, Actor actor) {
        return usuarios.cambiarEstado(id, datos.activo(), actor);
    }

    @PostMapping("/{id}/restablecer-contrasena")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void restablecer(@PathVariable Integer id, @Valid @RequestBody RestablecerPasswordIn datos, Actor actor) {
        usuarios.restablecerContrasena(id, datos.nuevaContrasena(), actor);
    }
}
