package ec.edu.uce.senalink.service;

import ec.edu.uce.senalink.entity.Accion;
import ec.edu.uce.senalink.entity.Nivel;
import ec.edu.uce.senalink.seguridad.Actor;
import java.util.LinkedHashMap;
import java.util.Map;

/** Datos de una fila de la bitácora. */
public final class Evento {
    final Accion accion;
    final Map<String, Object> detalle = new LinkedHashMap<>();
    Nivel nivel = Nivel.INFO;
    Integer usuarioId;
    String usuarioTexto;
    String ip;
    String entidad;
    String entidadId;

    private Evento(Accion accion) {
        this.accion = accion;
    }

    public static Evento de(Accion accion) {
        return new Evento(accion);
    }

    public Evento actor(Actor actor) {
        return usuario(actor.usuarioId()).ip(actor.ip());
    }

    public Evento usuario(Integer id) {
        usuarioId = id;
        return this;
    }

    public Evento usuarioTexto(String texto) {
        usuarioTexto = texto;
        return this;
    }

    public Evento ip(String valor) {
        ip = valor;
        return this;
    }

    public Evento nivel(Nivel valor) {
        nivel = valor;
        return this;
    }

    public Evento entidad(String nombre, Object id) {
        entidad = nombre;
        entidadId = String.valueOf(id);
        return this;
    }

    public Evento detalle(String clave, Object valor) {
        detalle.put(clave, valor);
        return this;
    }
}
