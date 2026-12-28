import { useEffect, useRef, useState } from "react";
import { createLocalLandmarkDetector } from "../services/landmarkDetector.js";
import { drawLandmarks } from "../services/landmarkOverlay.js";
import { openRecognitionSocket } from "../services/recognitionSocket.js";

const FRAMES_PER_SEQUENCE = 30;
const CAPTURE_INTERVAL_MS = 100;
// Los puntos se dibujan con más frecuencia que la captura para que sigan el movimiento.
const DETECTION_INTERVAL_MS = 50;
const NO_HANDS_WARNING_MS = 5000; // RF-02
const HANDS_LOST_MS = 500; // evita que el indicador parpadee si se pierde un fotograma
const MIN_FRAMES_WITH_HANDS = 0.8; // RF-03

const STOPPED = {
  capture: "Cámara detenida",
  message: "Activa la cámara para iniciar el reconocimiento.",
  server: "",
};

/** onRecognized recibe el texto de cada expresión que el servidor confirma (RF-05). */
export function useLandmarkRecognition(videoRef, canvasRef, enabled, onRecognized) {
  const [state, setState] = useState(STOPPED);
  const onRecognizedRef = useRef(onRecognized);

  useEffect(() => {
    onRecognizedRef.current = onRecognized;
  });

  useEffect(() => {
    if (!enabled) {
      setState(STOPPED);
      return undefined;
    }

    let disposed = false;
    let animationFrame = null;
    let detector = null;
    let connection = null;
    let frames = [];
    let framesWithHands = 0;
    let sequenceStartedAt = null;
    let lastDetectionAt = -Infinity;
    let lastCaptureAt = -Infinity;
    let lastVideoTime = -1;
    let handsSeenAt = null;
    let warnedNoHands = false;

    const update = (changes) => {
      if (disposed) return;
      setState((current) =>
        Object.keys(changes).some((key) => current[key] !== changes[key])
          ? { ...current, ...changes }
          : current,
      );
    };

    const onMessage = (message) => {
      if (message.type === "classification_result" && message.status === "recognized") {
        update({ message: "Seña reconocida: " + message.expression_text });
        onRecognizedRef.current(message.expression_text);
        return;
      }
      if (warnedNoHands) return;
      if (message.type === "validation_ack") {
        update({ message: "Seña recibida. Repítala para confirmarla." });
      } else if (message.type === "classification_result") {
        update({ message: "No se pudo reconocer la seña. Repítala con calma frente a la cámara." });
      } else if (message.type === "error") {
        update({ message: message.message || "El servidor rechazó la secuencia." });
      }
    };

    const resetSequence = () => {
      frames = [];
      framesWithHands = 0;
      sequenceStartedAt = null;
    };

    const showHandsStatus = (handsVisible, now) => {
      if (handsVisible) {
        handsSeenAt = now;
        if (warnedNoHands) {
          warnedNoHands = false;
          update({ message: "Manos detectadas. Realice la seña frente a la cámara." });
        }
        update({ capture: "Siguiendo las manos" });
        return;
      }
      const elapsed = now - handsSeenAt;
      if (elapsed >= HANDS_LOST_MS) update({ capture: "Buscando manos" });
      if (elapsed >= NO_HANDS_WARNING_MS && !warnedNoHands) {
        warnedNoHands = true;
        update({ message: "Coloque las manos frente a la cámara." });
      }
    };

    const captureFrame = (frame, handsVisible, now) => {
      // Una secuencia empieza cuando aparece al menos una mano (RF-02).
      if (frames.length === 0 && !handsVisible) return;
      if (sequenceStartedAt === null) sequenceStartedAt = now;
      const timestampMs = Math.round(now - sequenceStartedAt);
      if (frames.length > 0 && timestampMs <= frames.at(-1).timestamp_ms) return;

      frames.push({ timestamp_ms: timestampMs, ...frame });
      if (handsVisible) framesWithHands += 1;
      if (frames.length < FRAMES_PER_SEQUENCE) return;

      if (framesWithHands >= MIN_FRAMES_WITH_HANDS * FRAMES_PER_SEQUENCE) {
        connection.send({
          type: "landmark_sequence",
          schema_version: "1.0",
          sequence_id: crypto.randomUUID(),
          frames,
        });
      } else if (!warnedNoHands) {
        update({ message: "Las manos salieron del encuadre. Repita la seña frente a la cámara." });
      }
      resetSequence();
    };

    const processVideo = (now) => {
      if (disposed) return;
      animationFrame = requestAnimationFrame(processVideo);

      const video = videoRef.current;
      if (
        !video ||
        video.readyState < HTMLMediaElement.HAVE_CURRENT_DATA ||
        video.currentTime === lastVideoTime ||
        now - lastDetectionAt < DETECTION_INTERVAL_MS
      ) {
        return;
      }
      lastDetectionAt = now;
      lastVideoTime = video.currentTime;

      try {
        const { frame, hands } = detector.detect(video, now);
        const handsVisible = hands.length > 0;
        drawLandmarks(canvasRef.current, video, { hands, pose: frame.pose });
        showHandsStatus(handsVisible, now);
        if (now - lastCaptureAt >= CAPTURE_INTERVAL_MS) {
          lastCaptureAt = now;
          captureFrame(frame, handsVisible, now);
        }
      } catch (error) {
        update({
          capture: "Error de seguimiento",
          message:
            error instanceof Error
              ? error.message
              : "No se pudo procesar el fotograma localmente.",
        });
      }
    };

    const start = async () => {
      setState({
        capture: "Preparando seguimiento",
        message: "Cargando el seguimiento de manos y cuerpo…",
        server: "",
      });
      try {
        detector = await createLocalLandmarkDetector();
      } catch (error) {
        update({
          capture: "Seguimiento no disponible",
          message: error instanceof Error ? error.message : "No se pudo iniciar MediaPipe.",
        });
        return;
      }
      if (disposed) {
        detector.close();
        return;
      }

      update({
        capture: "Buscando manos",
        message: "Realice la seña frente a la cámara. El video no sale de este equipo.",
      });
      handsSeenAt = performance.now();
      // El seguimiento no espera al servidor: los puntos se ven aunque no haya conexión.
      connection = openRecognitionSocket({
        onMessage,
        onStatus: (server) => update({ server }),
      });
      animationFrame = requestAnimationFrame(processVideo);
    };

    void start();
    return () => {
      disposed = true;
      if (animationFrame !== null) cancelAnimationFrame(animationFrame);
      connection?.close();
      detector?.close();
      resetSequence();
    };
  }, [enabled, videoRef, canvasRef]);

  return state;
}
