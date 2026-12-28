package ec.edu.uce.senalink.controller;

import ec.edu.uce.senalink.dto.Usuarios.LoginIn;
import ec.edu.uce.senalink.dto.Usuarios.TokenOut;
import ec.edu.uce.senalink.dto.Usuarios.UsuarioOut;
import ec.edu.uce.senalink.seguridad.Actor;
import ec.edu.uce.senalink.seguridad.Publico;
import ec.edu.uce.senalink.service.AuthService;
import ec.edu.uce.senalink.service.UsuarioService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Acceso (RF-01). */
@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService auth;
    private final UsuarioService usuarios;

    public AuthController(AuthService auth, UsuarioService usuarios) {
        this.auth = auth;
        this.usuarios = usuarios;
    }

    /** Devuelve un token. Cinco intentos fallidos seguidos bloquean la cuenta 15 minutos. */
    @Publico
    @PostMapping("/login")
    public TokenOut iniciarSesion(@Valid @RequestBody LoginIn datos, HttpServletRequest peticion) {
        return auth.iniciarSesion(datos, peticion.getRemoteAddr());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cerrarSesion(Actor actor) {
        auth.cerrarSesion(actor);
    }

    @GetMapping("/me")
    public UsuarioOut yo(Actor actor) {
        return usuarios.obtener(actor.usuarioId());
    }
}
