package ec.edu.uce.senalink.reconocimiento;

/**
 * Estado del reconocimiento en una conexión: cuenta las secuencias seguidas con la misma expresión (RF-03).
 * Cada conexión procesa sus mensajes de uno en uno, por lo que no necesita sincronización.
 */
class Seguimiento {
    private String codigo;
    private int seguidas;
    private boolean falloRegistrado;

    /** Devuelve cuántas secuencias seguidas llevan la misma expresión, incluida esta. */
    int sumar(String nuevo) {
        seguidas = nuevo.equals(codigo) ? seguidas + 1 : 1;
        codigo = nuevo;
        return seguidas;
    }

    void reiniciar() {
        codigo = null;
        seguidas = 0;
    }

    /** True solo la primera vez, para no llenar la bitácora con el mismo fallo en cada secuencia. */
    boolean esPrimerFallo() {
        boolean primero = !falloRegistrado;
        falloRegistrado = true;
        return primero;
    }

    void servicioRecuperado() {
        falloRegistrado = false;
    }
}
