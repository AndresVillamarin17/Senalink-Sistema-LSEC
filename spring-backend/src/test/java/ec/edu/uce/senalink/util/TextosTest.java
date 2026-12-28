package ec.edu.uce.senalink.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TextosTest {
    @Test
    void normalizaSinTildesNiSignosYConservaLaEnie() {
        assertThat(Textos.normalizar("¿Me DUELE la  cabeza?")).isEqualTo("me duele la cabeza");
        assertThat(Textos.normalizar("Año, pingüino Ñandú")).isEqualTo("año pinguino ñandu");
        assertThat(Textos.normalizar("?!¿¡")).isEmpty();
    }

    @Test
    void descartaCaracteresInvisiblesPeroConservaSaltosDeLinea() {
        assertThat(Textos.soloVisibles(" ho\u0000la\u200B\nmundo ")).isEqualTo("hola\nmundo");
    }
}
