const configuredUrl = import.meta.env.VITE_RECOGNITION_WS_URL;
const defaultProtocol = window.location.protocol === "https:" ? "wss:" : "ws:";
const defaultHost = window.location.hostname || "127.0.0.1";
const SOCKET_URL =
  configuredUrl || defaultProtocol + "//" + defaultHost + ":8080/ws/reconocimiento";

// RF-02: si se pierde la conexión, se intenta hasta 3 veces y luego se avisa.
const RETRY_DELAYS_MS = [1000, 2000, 4000];

export function openRecognitionSocket({ onMessage, onStatus }) {
  let socket = null;
  let retries = 0;
  let retryTimer = null;
  let closed = false;

  const connect = () => {
    socket = new WebSocket(SOCKET_URL);

    socket.addEventListener("open", () => {
      if (!closed) onStatus("Conectado con el servidor.");
    });
    socket.addEventListener("message", (event) => {
      if (closed) return;
      // Se cuenta como recuperada solo cuando el servidor responde, no al abrir.
      retries = 0;
      let message;
      try {
        message = JSON.parse(event.data);
      } catch {
        onStatus("El servidor envió una respuesta que no se pudo interpretar.");
        return;
      }
      onMessage(message);
    });
    // Un fallo al conectar también termina en "close".
    socket.addEventListener("close", () => {
      if (closed) return;
      if (retries >= RETRY_DELAYS_MS.length) {
        onStatus(
          "Sin conexión con el servidor. Los puntos se siguen mostrando, pero las señas no se envían.",
        );
        return;
      }
      const delay = RETRY_DELAYS_MS[retries];
      retries += 1;
      onStatus(`Sin conexión con el servidor. Reintento ${retries} de ${RETRY_DELAYS_MS.length}…`);
      retryTimer = setTimeout(connect, delay);
    });
  };

  onStatus("Conectando con el servidor…");
  connect();

  return {
    /** Devuelve false si no hay conexión; la secuencia se descarta. */
    send(sequence) {
      if (socket.readyState !== WebSocket.OPEN) return false;
      socket.send(JSON.stringify(sequence));
      return true;
    },
    close() {
      closed = true;
      clearTimeout(retryTimer);
      if (
        socket.readyState === WebSocket.CONNECTING ||
        socket.readyState === WebSocket.OPEN
      ) {
        socket.close(1000, "Captura detenida");
      }
    },
  };
}
