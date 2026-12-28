package ec.edu.uce.senalink.reconocimiento;

import java.net.InetAddress;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

/** El WebSocket todavía no pide sesión, así que solo acepta conexiones de este mismo equipo. */
@Component
public class SoloLocalInterceptor implements HandshakeInterceptor {
    @Override
    public boolean beforeHandshake(ServerHttpRequest peticion, ServerHttpResponse respuesta,
                                   WebSocketHandler manejador, Map<String, Object> atributos) {
        InetAddress cliente = peticion.getRemoteAddress().getAddress();
        if (cliente != null && cliente.isLoopbackAddress()) {
            return true;
        }
        respuesta.setStatusCode(HttpStatus.FORBIDDEN);
        return false;
    }

    @Override
    public void afterHandshake(ServerHttpRequest peticion, ServerHttpResponse respuesta,
                               WebSocketHandler manejador, Exception error) {
        // No hay nada que hacer después de conectar.
    }
}
