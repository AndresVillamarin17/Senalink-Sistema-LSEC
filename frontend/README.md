# SeñaLink - Frontend

SeñaLink es una propuesta de sistema de comunicación inclusiva orientada a facilitar la interacción entre personas con discapacidad auditiva y el personal de atención del Hospital del Día de la Universidad Central del Ecuador (UCE), mediante el apoyo de la Lengua de Señas Ecuatoriana (LSEC).

Este repositorio contiene el desarrollo de la interfaz frontend del sistema.

## Tecnologías utilizadas

- React 19
- Vite
- JavaScript
- MediaPipe Tasks Vision 1.3.0
- HTML5
- CSS3

## Funcionalidades implementadas

Actualmente, la interfaz cuenta con:

- Pantalla de bienvenida e inicio de sesión demostrativo.
- Interfaz de atención para el personal de recepción.
- Activación de cámara desde el navegador y extracción local de landmarks con MediaPipe (requiere los modelos locales descritos abajo).
- Frases de atención rápida.
- Envío de mensajes personalizados.
- Visualización de mensajes para el paciente.
- Ventana independiente para mostrar los mensajes al paciente.
- Sincronización de mensajes entre las ventanas.
- Reproducción de mensajes mediante voz sintética.

## Requisitos

Para ejecutar el proyecto se necesita:

- Node.js.
- npm.
- Un navegador web actualizado.

## Instalación

1. Clonar el repositorio:

   ```bash
   git clone https://github.com/Andy17xdxd/Senalink-Sistema-LSEC.git
   ```

2. Ingresar a la carpeta del frontend:

   ```bash
   cd Senalink-Sistema-LSEC/frontend
   ```

3. Instalar las dependencias:

   ```bash
   npm install
   ```

## Ejecución en desarrollo

Iniciar el servidor local:

```bash
npm run dev
```

Vite mostrará la dirección local para abrir el sistema en el navegador.

## Otros comandos

Construir la versión de producción:

```bash
npm run build
```

Ejecutar la revisión de código:

```bash
npm run lint
```

Previsualizar la compilación:

```bash
npm run preview
```

## Estado actual del desarrollo

El frontend cuenta con una interfaz funcional y componentes de interacción demostrativos.

**Importante:** Algunas funcionalidades todavía no están conectadas con la lógica definitiva del sistema. El inicio de sesión es demostrativo y las frases rápidas no generan traducciones reales a LSEC. El reconocimiento de señas ya usa el backend; el resto de los servicios (sesión, catálogo y respuesta visual) queda pendiente de integrar.

## Captura local con MediaPipe

La rama de desarrollo incluye un primer puente entre la cámara, MediaPipe Tasks Vision y el WebSocket del backend:

- MediaPipe procesa el elemento de video en el navegador.
- Se agrupan 30 fotogramas por secuencia y se envían landmarks estructurados según `docs/contratos/landmarks.md`.
- El servidor clasifica cada secuencia. Cuando confirma una expresión, su texto aparece en "Transcripción recibida" y en el historial, y se lee en voz alta si la voz está activada. Necesita Spring Boot y el clasificador (`spring-backend/README.md`).
- El video no se serializa ni se envía al backend.
- Al activar la cámara se dibujan sobre la vista previa los puntos de las manos, los brazos y el torso. El seguimiento funciona aunque el servidor esté apagado.
- Si no aparece ninguna mano en 5 segundos, se pide colocarlas frente a la cámara (RF-02). Una secuencia empieza cuando se detecta una mano y se descarta si menos del 80 % de sus fotogramas tiene manos (RF-03).
- Si se pierde la conexión con el servidor, se intenta recuperarla hasta 3 veces y luego se avisa. Para volver a intentarlo, detén y activa la cámara.

La dependencia `@mediapipe/tasks-vision` está fijada en `package.json`. Antes de iniciar Vite, el script `predev` copia los archivos WASM desde `node_modules` a `public/mediapipe/wasm/`; el build hace lo mismo. Para que el detector cargue, coloca los modelos obtenidos de las páginas oficiales en:

- `public/models/hand_landmarker.task`
- `public/models/pose_landmarker_lite.task`

Los modelos son archivos locales ignorados por Git. No se incluyen en el repositorio. Descárgalos desde las páginas oficiales de [Hand Landmarker](https://developers.google.com/edge/mediapipe/solutions/vision/hand_landmarker?tab=Web) y [Pose Landmarker](https://developers.google.com/edge/mediapipe/solutions/vision/pose_landmarker?tab=Web). No uses rutas CDN para el WASM ni para los modelos en el entorno de pacientes.

Configura el endpoint en `.env.local`, tomando como base `.env.example`. El valor local predeterminado es `ws://127.0.0.1:8080/ws/reconocimiento` (Spring Boot); el endpoint actual solo admite conexiones locales. Un despliegue requerirá `wss://`, autenticación para WebSocket y revisión de la configuración de red.

**Revisión de privacidad pendiente:** la documentación de MediaPipe indica que las imágenes y el video se procesan en el dispositivo y no se envían a Google, pero la biblioteca también transmite métricas de uso y rendimiento. El equipo debe revisar esa telemetría antes de usar la aplicación con pacientes y definir si requiere controles adicionales o consentimiento.

## Proyecto académico

**Proyecto:** SeñaLink  
**Institución:** Universidad Central del Ecuador (UCE)  
**Área de aplicación:** Hospital del Día UCE  
**Módulo:** Frontend
