import { HandLandmarker, PoseLandmarker } from "@mediapipe/tasks-vision";

const HAND_COLOR = "#e9825b";
const BODY_COLOR = "rgb(255 255 255 / 75%)";
const OUTLINE_COLOR = "#244b8f";
const MIN_VISIBILITY = 0.5;

// Hombros, brazos y torso. La cara y las piernas se envían en el contrato, pero no se dibujan.
const BODY_POINTS = new Set([11, 12, 13, 14, 15, 16, 23, 24]);
const BODY_CONNECTIONS = PoseLandmarker.POSE_CONNECTIONS.filter(
  ({ start, end }) => BODY_POINTS.has(start) && BODY_POINTS.has(end),
);

function drawSkeleton(context, points, connections, { color, lineWidth, radius }) {
  const { width, height } = context.canvas;

  context.strokeStyle = color;
  context.lineWidth = lineWidth;
  context.beginPath();
  connections.forEach(({ start, end }) => {
    const from = points[start];
    const to = points[end];
    if (!from || !to) return;
    context.moveTo(from.x * width, from.y * height);
    context.lineTo(to.x * width, to.y * height);
  });
  context.stroke();

  context.fillStyle = "#ffffff";
  context.strokeStyle = OUTLINE_COLOR;
  context.lineWidth = Math.max(1, radius / 2);
  points.forEach((point) => {
    if (!point) return;
    context.beginPath();
    context.arc(point.x * width, point.y * height, radius, 0, 2 * Math.PI);
    context.fill();
    context.stroke();
  });
}

/**
 * Dibuja los puntos detectados. El lienzo usa la resolución del video y el mismo CSS
 * (recorte y espejo), así que los puntos coinciden con la imagen.
 */
export function drawLandmarks(canvas, video, { hands, pose }) {
  if (!canvas || !video.videoWidth) return;
  if (canvas.width !== video.videoWidth || canvas.height !== video.videoHeight) {
    canvas.width = video.videoWidth;
    canvas.height = video.videoHeight;
  }

  const context = canvas.getContext("2d");
  context.clearRect(0, 0, canvas.width, canvas.height);
  context.lineCap = "round";
  const unit = Math.max(canvas.width, canvas.height) / 640;

  if (pose) {
    const body = pose.map((point, index) =>
      BODY_POINTS.has(index) && (point.visibility ?? 1) >= MIN_VISIBILITY ? point : null,
    );
    drawSkeleton(context, body, BODY_CONNECTIONS, {
      color: BODY_COLOR,
      lineWidth: 3 * unit,
      radius: 4 * unit,
    });
  }
  hands.forEach((points) => {
    drawSkeleton(context, points, HandLandmarker.HAND_CONNECTIONS, {
      color: HAND_COLOR,
      lineWidth: 3 * unit,
      radius: 3 * unit,
    });
  });
}
