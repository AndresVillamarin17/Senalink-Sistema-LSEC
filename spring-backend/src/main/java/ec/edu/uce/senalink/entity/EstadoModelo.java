package ec.edu.uce.senalink.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.DynamicUpdate;

/** Fila única (id = 1): indica si el modelo está pendiente de entrenamiento (RF-10). */
@Entity
@Table(name = "estado_modelo")
@DynamicUpdate
public class EstadoModelo {

    @Id
    private Integer id;

    @Column(name = "pendiente_entrenamiento", nullable = false)
    private boolean pendienteEntrenamiento;

    @Column(nullable = false)
    private int version;

    @Column(name = "ultima_modificacion_catalogo")
    private Instant ultimaModificacionCatalogo;

    @Column(name = "ultimo_entrenamiento")
    private Instant ultimoEntrenamiento;

    public Integer getId() {
        return id;
    }

    public boolean isPendienteEntrenamiento() {
        return pendienteEntrenamiento;
    }

    public void setPendienteEntrenamiento(boolean pendienteEntrenamiento) {
        this.pendienteEntrenamiento = pendienteEntrenamiento;
    }

    public int getVersion() {
        return version;
    }

    public void setVersion(int version) {
        this.version = version;
    }

    public Instant getUltimaModificacionCatalogo() {
        return ultimaModificacionCatalogo;
    }

    public void setUltimaModificacionCatalogo(Instant ultimaModificacionCatalogo) {
        this.ultimaModificacionCatalogo = ultimaModificacionCatalogo;
    }

    public Instant getUltimoEntrenamiento() {
        return ultimoEntrenamiento;
    }

    public void setUltimoEntrenamiento(Instant ultimoEntrenamiento) {
        this.ultimoEntrenamiento = ultimoEntrenamiento;
    }
}
