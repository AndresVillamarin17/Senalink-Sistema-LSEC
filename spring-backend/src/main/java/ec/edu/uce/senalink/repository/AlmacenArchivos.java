package ec.edu.uce.senalink.repository;

import ec.edu.uce.senalink.config.SenalinkProperties;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Archivos de los recursos visuales en disco. La base solo guarda su ruta, relativa a la carpeta. */
@Component
public class AlmacenArchivos {
    private final Path base;

    public AlmacenArchivos(SenalinkProperties propiedades) throws IOException {
        base = Path.of(propiedades.storageDir()).toAbsolutePath().normalize();
        Files.createDirectories(base);
    }

    /** Se usa dentro de una transacción: si esta falla, el archivo se borra. Devuelve la ruta relativa. */
    public String guardar(byte[] datos, String sha256, String extension) {
        String ruta = "recursos/" + sha256.substring(0, 2) + "/"
                + UUID.randomUUID().toString().replace("-", "") + extension;
        Path destino = base.resolve(ruta);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int estado) {
                if (estado == STATUS_ROLLED_BACK) {
                    borrar(destino);
                }
            }
        });
        try {
            Files.createDirectories(destino.getParent());
            Files.write(destino, datos);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return ruta;
    }

    /** Vacío si el archivo no existe o la ruta sale de la carpeta. */
    public Optional<Path> buscar(String ruta) {
        return Optional.of(base.resolve(ruta).normalize())
                .filter(archivo -> archivo.startsWith(base) && Files.isRegularFile(archivo));
    }

    private static void borrar(Path archivo) {
        try {
            Files.deleteIfExists(archivo);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
