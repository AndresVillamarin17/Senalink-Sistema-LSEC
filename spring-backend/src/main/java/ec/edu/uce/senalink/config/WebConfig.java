package ec.edu.uce.senalink.config;

import ec.edu.uce.senalink.entity.Nivel;
import ec.edu.uce.senalink.entity.RolUsuario;
import ec.edu.uce.senalink.seguridad.ActorArgumentResolver;
import ec.edu.uce.senalink.seguridad.ControlAccesoInterceptor;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.format.FormatterRegistry;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import tools.jackson.databind.MapperFeature;
import tools.jackson.databind.cfg.CoercionAction;
import tools.jackson.databind.cfg.CoercionInputShape;
import tools.jackson.databind.type.LogicalType;

@Configuration
public class WebConfig implements WebMvcConfigurer {
    private final SenalinkProperties propiedades;
    private final ControlAccesoInterceptor controlAcceso;

    public WebConfig(SenalinkProperties propiedades, ControlAccesoInterceptor controlAcceso) {
        this.propiedades = propiedades;
        this.controlAcceso = controlAcceso;
    }

    @Override
    public void addCorsMappings(CorsRegistry registro) {
        registro.addMapping("/**")
                .allowedOrigins(propiedades.corsOrigins().toArray(String[]::new))
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE")
                .allowedHeaders("Authorization", "Content-Type")
                .allowCredentials(false);
    }

    @Override
    public void addInterceptors(InterceptorRegistry registro) {
        registro.addInterceptor(controlAcceso);
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(new ActorArgumentResolver());
    }

    @Override
    public void addFormatters(FormatterRegistry registro) {
        registro.addConverter(String.class, RolUsuario.class, RolUsuario::desde);
        registro.addConverter(String.class, Nivel.class, Nivel::desde);
        registro.addConverter(String.class, Instant.class, WebConfig::leerFecha);
    }

    /** Acepta fecha y hora con zona, fecha y hora sin zona, o solo la fecha (hora local del servidor). */
    static Instant leerFecha(String texto) {
        String t = texto.strip();
        if (t.length() == 10) {
            return LocalDate.parse(t).atStartOfDay(ZoneId.systemDefault()).toInstant();
        }
        if (t.matches(".*(Z|z|[+-]\\d{2}:?\\d{2})$")) {
            return OffsetDateTime.parse(t).toInstant();
        }
        return LocalDateTime.parse(t).atZone(ZoneId.systemDefault()).toInstant();
    }

    /** JSON estricto: un número no vale como texto, ni un texto como número o booleano. */
    @Bean
    static JsonMapperBuilderCustomizer jsonEstricto() {
        return builder -> builder
                .disable(MapperFeature.ALLOW_COERCION_OF_SCALARS)
                .withCoercionConfig(LogicalType.Textual, c -> c
                        .setCoercion(CoercionInputShape.Integer, CoercionAction.Fail)
                        .setCoercion(CoercionInputShape.Float, CoercionAction.Fail)
                        .setCoercion(CoercionInputShape.Boolean, CoercionAction.Fail));
    }
}
