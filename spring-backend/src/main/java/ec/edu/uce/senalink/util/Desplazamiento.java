package ec.edu.uce.senalink.util;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/** Paginación por "limite" y "desplazamiento", que no exige que uno sea múltiplo del otro. */
public record Desplazamiento(int limite, long desplazamiento, Sort orden) implements Pageable {
    @Override
    public int getPageNumber() {
        return (int) (desplazamiento / limite);
    }

    @Override
    public int getPageSize() {
        return limite;
    }

    @Override
    public long getOffset() {
        return desplazamiento;
    }

    @Override
    public Sort getSort() {
        return orden;
    }

    @Override
    public Pageable next() {
        return new Desplazamiento(limite, desplazamiento + limite, orden);
    }

    @Override
    public Pageable previousOrFirst() {
        return new Desplazamiento(limite, Math.max(0, desplazamiento - limite), orden);
    }

    @Override
    public Pageable first() {
        return new Desplazamiento(limite, 0, orden);
    }

    @Override
    public Pageable withPage(int pagina) {
        return new Desplazamiento(limite, (long) pagina * limite, orden);
    }

    @Override
    public boolean hasPrevious() {
        return desplazamiento > 0;
    }
}
