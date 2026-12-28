package ec.edu.uce.senalink.seguridad;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import ec.edu.uce.senalink.config.SenalinkProperties;
import java.nio.charset.StandardCharsets;
import java.text.ParseException;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Tokens JWT firmados con HS256. "sub" es el id del usuario y "jti" el de la sesión. */
@Component
public class Tokens {
    private final byte[] clave;
    private final Duration vidaMaxima;

    public Tokens(SenalinkProperties propiedades) {
        clave = propiedades.secretKey().getBytes(StandardCharsets.UTF_8);
        vidaMaxima = Duration.ofHours(propiedades.tokenMaxHoras());
    }

    public record Datos(Integer usuarioId, UUID sesionId) {
    }

    public String crear(Integer usuarioId, UUID sesionId) {
        Instant ahora = Instant.now();
        SignedJWT token = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), new JWTClaimsSet.Builder()
                .subject(usuarioId.toString())
                .jwtID(sesionId.toString())
                .issueTime(Date.from(ahora))
                .expirationTime(Date.from(ahora.plus(vidaMaxima)))
                .build());
        try {
            token.sign(new MACSigner(clave));
        } catch (JOSEException e) {
            throw new IllegalStateException("No se pudo firmar el token", e);
        }
        return token.serialize();
    }

    /** Vacío si el token está mal formado, vencido o firmado con otra clave o algoritmo. */
    public Optional<Datos> leer(String texto) {
        try {
            SignedJWT token = SignedJWT.parse(texto);
            JWTClaimsSet datos = token.getJWTClaimsSet();
            if (!JWSAlgorithm.HS256.equals(token.getHeader().getAlgorithm())
                    || !token.verify(new MACVerifier(clave))
                    || datos.getExpirationTime() == null
                    || !datos.getExpirationTime().toInstant().isAfter(Instant.now())
                    || datos.getSubject() == null || datos.getJWTID() == null) {
                return Optional.empty();
            }
            return Optional.of(new Datos(Integer.valueOf(datos.getSubject()), UUID.fromString(datos.getJWTID())));
        } catch (ParseException | JOSEException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
