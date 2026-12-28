package ec.edu.uce.senalink.util;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class FormatosTest {
    @Test
    void reconoceCadaFormatoPorSuFirma() {
        assertThat(Formatos.detectar(bytes("\u0089PNG\r\n\u001a\n..."))).contains(Formatos.PNG);
        assertThat(Formatos.detectar(bytes("GIF89a..."))).contains(Formatos.GIF);
        assertThat(Formatos.detectar(bytes("RIFF....WEBP"))).contains(Formatos.WEBP);
        assertThat(Formatos.detectar(bytes("\u00ff\u00d8\u00ff..."))).contains(Formatos.JPEG);
        assertThat(Formatos.detectar(bytes("....ftypmp42"))).contains(Formatos.MP4);
        assertThat(Formatos.detectar(bytes("\u001aE\u00df\u00a3..."))).contains(Formatos.WEBM);
    }

    @Test
    void rechazaOtrosContenidosYArchivosCortos() {
        assertThat(Formatos.detectar(bytes("esto es texto"))).isEmpty();
        assertThat(Formatos.detectar(bytes("RIFF"))).isEmpty();
        assertThat(Formatos.detectar(new byte[0])).isEmpty();
    }

    private static byte[] bytes(String texto) {
        return texto.getBytes(StandardCharsets.ISO_8859_1);
    }
}
