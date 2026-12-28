package ec.edu.uce.senalink.config;

import ec.edu.uce.senalink.reconocimiento.ReconocimientoHandler;
import ec.edu.uce.senalink.reconocimiento.SoloLocalInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.server.standard.ServletServerContainerFactoryBean;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {
    /** Una secuencia completa ocupa unos 90 KB. Un mensaje mayor que este límite cierra la conexión. */
    private static final int MAX_MENSAJE = 1_000_000;

    private final ReconocimientoHandler reconocimiento;
    private final SoloLocalInterceptor soloLocal;
    private final SenalinkProperties propiedades;

    public WebSocketConfig(ReconocimientoHandler reconocimiento, SoloLocalInterceptor soloLocal,
                           SenalinkProperties propiedades) {
        this.reconocimiento = reconocimiento;
        this.soloLocal = soloLocal;
        this.propiedades = propiedades;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registro) {
        registro.addHandler(reconocimiento, "/ws/reconocimiento")
                .addInterceptors(soloLocal)
                .setAllowedOrigins(propiedades.corsOrigins().toArray(String[]::new));
    }

    @Bean
    static ServletServerContainerFactoryBean limitesWebSocket() {
        ServletServerContainerFactoryBean limites = new ServletServerContainerFactoryBean();
        limites.setMaxTextMessageBufferSize(MAX_MENSAJE);
        return limites;
    }
}
