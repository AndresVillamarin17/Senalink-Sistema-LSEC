package ec.edu.uce.senalink.reconocimiento;

import java.io.IOException;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.databind.json.JsonMapper;

/** Recibe secuencias de landmarks y responde a cada una. El contenido no se escribe en los registros. */
@Component
public class ReconocimientoHandler extends TextWebSocketHandler {
    private static final String SEGUIMIENTO = "seguimiento";

    private final ReconocimientoService servicio;
    private final JsonMapper json;

    public ReconocimientoHandler(ReconocimientoService servicio, JsonMapper json) {
        this.servicio = servicio;
        this.json = json;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession sesion) {
        sesion.getAttributes().put(SEGUIMIENTO, new Seguimiento());
    }

    @Override
    protected void handleTextMessage(WebSocketSession sesion, TextMessage mensaje) throws IOException {
        Seguimiento seguimiento = (Seguimiento) sesion.getAttributes().get(SEGUIMIENTO);
        sesion.sendMessage(new TextMessage(
                json.writeValueAsString(servicio.procesar(mensaje.getPayload(), seguimiento))));
    }
}
