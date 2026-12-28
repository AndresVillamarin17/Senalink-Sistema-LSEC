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
import java.util.List;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Secuencias de números (nunca imágenes) para entrenar el modelo (RF-10). */
@Entity
@Table(name = "muestra_entrenamiento")
@DynamicUpdate
public class MuestraEntrenamiento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "expresion_id", nullable = false)
    private Integer expresionId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private List<List<Double>> secuencia;

    @Column(name = "num_fotogramas", nullable = false)
    private int numFotogramas;

    @Column(name = "creado_en", nullable = false, updatable = false)
    private Instant creadoEn;

    @Column(name = "creado_por_id")
    private Integer creadoPorId;

    @PrePersist
    void alCrear() {
        creadoEn = Reloj.ahora();
    }

    public Integer getId() {
        return id;
    }

    public Integer getExpresionId() {
        return expresionId;
    }

    public void setExpresionId(Integer expresionId) {
        this.expresionId = expresionId;
    }

    public List<List<Double>> getSecuencia() {
        return secuencia;
    }

    public void setSecuencia(List<List<Double>> secuencia) {
        this.secuencia = secuencia;
    }

    public int getNumFotogramas() {
        return numFotogramas;
    }

    public void setNumFotogramas(int numFotogramas) {
        this.numFotogramas = numFotogramas;
    }

    public Instant getCreadoEn() {
        return creadoEn;
    }

    public Integer getCreadoPorId() {
        return creadoPorId;
    }

    public void setCreadoPorId(Integer creadoPorId) {
        this.creadoPorId = creadoPorId;
    }
}
