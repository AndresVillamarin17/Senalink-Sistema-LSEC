import {
  FilesetResolver,
  HandLandmarker,
  PoseLandmarker,
} from "@mediapipe/tasks-vision";

const publicAsset = (path) => import.meta.env.BASE_URL + path;
const HAND_MODEL = publicAsset("models/hand_landmarker.task");
const POSE_MODEL = publicAsset("models/pose_landmarker_lite.task");

function pointFromMediaPipe(point) {
  if (![point.x, point.y, point.z].every(Number.isFinite)) {
    throw new Error("MediaPipe produjo coordenadas no válidas.");
  }
  return { x: point.x, y: point.y, z: point.z };
}

function handFromResult(result, index) {
  const classification = result.handedness?.[index]?.[0];
  const side = classification?.categoryName;
  if (side !== "Left" && side !== "Right") return null;

  const landmarks = result.landmarks[index];
  if (!Array.isArray(landmarks) || landmarks.length !== 21) {
    throw new Error("MediaPipe no devolvió los 21 puntos de una mano.");
  }

  // La etiqueta corresponde a la mano de la persona porque el fotograma llega sin espejo:
  // el espejo de la vista es solo CSS. No se debe invertir (tasks-vision 1.3.0).
  return {
    side: side.toLowerCase(),
    value: {
      score: classification.score,
      landmarks: landmarks.map(pointFromMediaPipe),
    },
  };
}

function frameFromResults(handResult, poseResult) {
  const hands = { left: null, right: null };
  handResult.landmarks.forEach((_, index) => {
    const detected = handFromResult(handResult, index);
    if (!detected) return;
    // A veces MediaPipe da la misma etiqueta a las dos manos; la segunda ocupa el lado libre.
    // El servidor corrige después los lados con las muñecas de la postura.
    const other = detected.side === "left" ? "right" : "left";
    hands[hands[detected.side] ? other : detected.side] = detected.value;
  });

  const posePoints = poseResult.landmarks?.[0];
  let pose = null;
  if (posePoints) {
    if (posePoints.length !== 33) {
      throw new Error("MediaPipe no devolvió los 33 puntos de postura.");
    }
    pose = posePoints.map((point) => ({
      ...pointFromMediaPipe(point),
      visibility: Number.isFinite(point.visibility) ? point.visibility : null,
      presence: Number.isFinite(point.presence) ? point.presence : null,
    }));
  }

  return { hands, pose };
}

/**
 * Loads the Tasks Vision runtime and task models from this frontend's own origin.
 * The video element is processed locally; callers send only the returned landmarks.
 */
export async function createLocalLandmarkDetector() {
  const vision = await FilesetResolver.forVisionTasks(
    publicAsset("mediapipe/wasm"),
  );
  let hands;
  let pose;

  try {
    hands = await HandLandmarker.createFromOptions(vision, {
      baseOptions: { modelAssetPath: HAND_MODEL, delegate: "CPU" },
      runningMode: "VIDEO",
      numHands: 2,
    });
    pose = await PoseLandmarker.createFromOptions(vision, {
      baseOptions: { modelAssetPath: POSE_MODEL, delegate: "CPU" },
      runningMode: "VIDEO",
      numPoses: 1,
    });
  } catch (error) {
    hands?.close();
    pose?.close();
    throw new Error(
      "No se pudieron cargar los modelos locales de MediaPipe. Revisa frontend/public/models.",
      { cause: error },
    );
  }

  return {
    detect(video, timestampMs) {
      const handResult = hands.detectForVideo(video, timestampMs);
      const poseResult = pose.detectForVideo(video, timestampMs);
      // "frame" sigue el contrato; "hands" trae todas las manos detectadas para dibujarlas.
      return {
        frame: frameFromResults(handResult, poseResult),
        hands: handResult.landmarks,
      };
    },
    close() {
      hands.close();
      pose.close();
    },
  };
}
