package ec.edu.uce.senalink.entity;

import ec.edu.uce.senalink.util.Reloj;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.DynamicUpdate;

/** Un recurso visual por letra del alfabeto manual (RF-09, RF-10). */
@Entity
@Table(name = "letra_alfabeto")
@DynamicUpdate
public class LetraAlfabeto {

    @Id
    @Column(length = 1)
    private String letra;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "recurso_id")
    private RecursoVisual recurso;

    @Column(name = "actualizado_en", nullable = false)
    private Instant actualizadoEn;

    @PrePersist
    @PreUpdate
    void alGuardar() {
        actualizadoEn = Reloj.ahora();
    }

    public String getLetra() {
        return letra;
    }

    public void setLetra(String letra) {
        this.letra = letra;
    }

    public RecursoVisual getRecurso() {
        return recurso;
    }

    public void setRecurso(RecursoVisual recurso) {
        this.recurso = recurso;
    }

    public Instant getActualizadoEn() {
        return actualizadoEn;
    }
}
