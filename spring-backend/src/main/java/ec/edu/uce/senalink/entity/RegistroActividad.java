package ec.edu.uce.senalink.entity;

import ec.edu.uce.senalink.util.Reloj;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Map;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Bitácora de solo inserción (RNF-07). Un trigger de la base rechaza UPDATE y DELETE. */
@Entity
@Table(name = "registro_actividad")
public class RegistroActividad {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false)
    private Instant fecha;

    @Column(name = "usuario_id")
    private Integer usuarioId;

    @Column(name = "usuario_texto", length = 150)
    private String usuarioTexto;

    @Column(length = 12, nullable = false)
    private String nivel;

    @Column(length = 50, nullable = false)
    private String accion;

    @Column(length = 50)
    private String entidad;

    @Column(name = "entidad_id", length = 50)
    private String entidadId;

    @JdbcTypeCode(SqlTypes.JSON)
    private Map<String, Object> detalle;

    @Column(length = 45)
    private String ip;

    @PrePersist
    void alCrear() {
        fecha = Reloj.ahora();
    }

    public Long getId() {
        return id;
    }

    public Instant getFecha() {
        return fecha;
    }

    public Integer getUsuarioId() {
        return usuarioId;
    }

    public void setUsuarioId(Integer usuarioId) {
        this.usuarioId = usuarioId;
    }

    public String getUsuarioTexto() {
        return usuarioTexto;
    }

    public void setUsuarioTexto(String usuarioTexto) {
        this.usuarioTexto = usuarioTexto;
    }

    public String getNivel() {
        return nivel;
    }

    public void setNivel(String nivel) {
        this.nivel = nivel;
    }

    public String getAccion() {
        return accion;
    }

    public void setAccion(String accion) {
        this.accion = accion;
    }

    public String getEntidad() {
        return entidad;
    }

    public void setEntidad(String entidad) {
        this.entidad = entidad;
    }

    public String getEntidadId() {
        return entidadId;
    }

    public void setEntidadId(String entidadId) {
        this.entidadId = entidadId;
    }

    public Map<String, Object> getDetalle() {
        return detalle;
    }

    public void setDetalle(Map<String, Object> detalle) {
        this.detalle = detalle;
    }

    public String getIp() {
        return ip;
    }

    public void setIp(String ip) {
        this.ip = ip;
    }
}
