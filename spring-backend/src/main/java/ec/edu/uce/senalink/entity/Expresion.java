package ec.edu.uce.senalink.entity;

import ec.edu.uce.senalink.util.Reloj;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.DynamicUpdate;

/** Catálogo de expresiones de la LSEC (RF-10). */
@Entity
@Table(name = "expresion")
@DynamicUpdate
public class Expresion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(length = 50, nullable = false, unique = true)
    private String codigo;

    @Column(length = 100, nullable = false)
    private String texto;

    @Column(name = "texto_normalizado", length = 100, nullable = false, unique = true)
    private String textoNormalizado;

    @Column(length = 50, nullable = false)
    private String categoria;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "recurso_id")
    private RecursoVisual recurso;

    @Column(nullable = false)
    private boolean activa = true;

    @Column(name = "creado_en", nullable = false, updatable = false)
    private Instant creadoEn;

    @Column(name = "actualizado_en", nullable = false)
    private Instant actualizadoEn;

    @Column(name = "creado_por_id")
    private Integer creadoPorId;

    @PrePersist
    void alCrear() {
        creadoEn = Reloj.ahora();
        actualizadoEn = creadoEn;
    }

    @PreUpdate
    void alEditar() {
        actualizadoEn = Reloj.ahora();
    }

    public Integer getId() {
        return id;
    }

    public String getCodigo() {
        return codigo;
    }

    public void setCodigo(String codigo) {
        this.codigo = codigo;
    }

    public String getTexto() {
        return texto;
    }

    public void setTexto(String texto) {
        this.texto = texto;
    }

    public String getTextoNormalizado() {
        return textoNormalizado;
    }

    public void setTextoNormalizado(String textoNormalizado) {
        this.textoNormalizado = textoNormalizado;
    }

    public String getCategoria() {
        return categoria;
    }

    public void setCategoria(String categoria) {
        this.categoria = categoria;
    }

    public RecursoVisual getRecurso() {
        return recurso;
    }

    public void setRecurso(RecursoVisual recurso) {
        this.recurso = recurso;
    }

    public boolean isActiva() {
        return activa;
    }

    public void setActiva(boolean activa) {
        this.activa = activa;
    }

    public Instant getCreadoEn() {
        return creadoEn;
    }

    public Instant getActualizadoEn() {
        return actualizadoEn;
    }

    public Integer getCreadoPorId() {
        return creadoPorId;
    }

    public void setCreadoPorId(Integer creadoPorId) {
        this.creadoPorId = creadoPorId;
    }
}
