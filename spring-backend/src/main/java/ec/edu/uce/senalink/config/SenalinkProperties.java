package ec.edu.uce.senalink.config;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Valores de application.yml, que a su vez se leen de variables de entorno o del archivo .env. */
@Validated
@ConfigurationProperties("senalink")
public record SenalinkProperties(
        @NotNull @Size(min = 32, message = "SECRET_KEY debe tener al menos 32 caracteres") String secretKey,
        @Min(1) int tokenMaxHoras,
        @Min(1) int inactividadMinutos,
        @Min(1) int maxIntentosFallidos,
        @Min(1) int bloqueoMinutos,
        @Min(4) int bcryptRounds,
        @Min(1) int maxRecursoMb,
        @Min(1) int maxExpresionesActivas,
        @Min(0) int minExpresionesActivas,
        @Min(1) int maxFotogramas,
        @Min(1) int dimVector,
        @NotBlank String storageDir,
        @NotBlank String inferenciaUrl,
        @DecimalMin("0") @DecimalMax("1") double umbralConfianza,
        @Min(1) int confirmaciones,
        @NotNull List<String> corsOrigins) {

    public int maxRecursoBytes() {
        return maxRecursoMb * 1024 * 1024;
    }

    /** No se muestra la clave si alguien imprime la configuración. */
    @Override
    public String toString() {
        return "SenalinkProperties[storageDir=" + storageDir + ", corsOrigins=" + corsOrigins + "]";
    }
}
