# Contrato de datos de landmarks v1

**Proyecto:** Señalink  
**Versión del esquema:** 1.0  
**Estado:** propuesta técnica para revisión del equipo

## 1. Propósito y límites

Este contrato fija el orden y significado de los puntos que MediaPipe produce para manos y postura, y el mensaje JSON que el navegador enviará al servidor mediante WebSocket seguro (WSS). La cámara y el procesamiento de imagen permanecen en el navegador. Se transmiten solo coordenadas numéricas, nunca video ni fotogramas. Cada secuencia contiene de 1 a 30 fotogramas, de acuerdo con RF-02. El servidor valida y clasifica los datos en memoria y los descarta al responder, sin persistirlos en la base de datos ni en logs.

El contrato describe transporte, no el vector interno del clasificador. El preprocesamiento que comparten el entrenamiento y la inferencia está en §9.

## 2. Qué es un landmark

Un landmark es un punto de referencia estimado por MediaPipe y expresado como coordenadas y atributos de confianza. No representa un píxel ni una imagen. El índice es su posición en la lista: no se reordenan los puntos espacialmente.

## 3. Mano: orden canónico de 21 puntos

Cada mano detectada debe llevar exactamente 21 puntos en este orden:

| Índice | Nombre |
|---:|---|
| 0 | `WRIST` |
| 1 | `THUMB_CMC` |
| 2 | `THUMB_MCP` |
| 3 | `THUMB_IP` |
| 4 | `THUMB_TIP` |
| 5 | `INDEX_FINGER_MCP` |
| 6 | `INDEX_FINGER_PIP` |
| 7 | `INDEX_FINGER_DIP` |
| 8 | `INDEX_FINGER_TIP` |
| 9 | `MIDDLE_FINGER_MCP` |
| 10 | `MIDDLE_FINGER_PIP` |
| 11 | `MIDDLE_FINGER_DIP` |
| 12 | `MIDDLE_FINGER_TIP` |
| 13 | `RING_FINGER_MCP` |
| 14 | `RING_FINGER_PIP` |
| 15 | `RING_FINGER_DIP` |
| 16 | `RING_FINGER_TIP` |
| 17 | `PINKY_MCP` |
| 18 | `PINKY_PIP` |
| 19 | `PINKY_DIP` |
| 20 | `PINKY_TIP` |

Cada punto lleva `x`, `y`, `z`. Para landmarks de imagen, `x` e `y` se normalizan respecto al ancho y alto; `z` es profundidad relativa con origen en la muñeca (punto 0) y escala aproximadamente comparable a `x`. No equivale a distancia física.

## 4. Postura: orden canónico de 33 puntos

La lista de postura debe conservar exactamente este orden:

| Índice | Nombre |
|---:|---|
| 0 | `nose` |
| 1 | `left_eye_inner` |
| 2 | `left_eye` |
| 3 | `left_eye_outer` |
| 4 | `right_eye_inner` |
| 5 | `right_eye` |
| 6 | `right_eye_outer` |
| 7 | `left_ear` |
| 8 | `right_ear` |
| 9 | `mouth_left` |
| 10 | `mouth_right` |
| 11 | `left_shoulder` |
| 12 | `right_shoulder` |
| 13 | `left_elbow` |
| 14 | `right_elbow` |
| 15 | `left_wrist` |
| 16 | `right_wrist` |
| 17 | `left_pinky` |
| 18 | `right_pinky` |
| 19 | `left_index` |
| 20 | `right_index` |
| 21 | `left_thumb` |
| 22 | `right_thumb` |
| 23 | `left_hip` |
| 24 | `right_hip` |
| 25 | `left_knee` |
| 26 | `right_knee` |
| 27 | `left_ankle` |
| 28 | `right_ankle` |
| 29 | `left_heel` |
| 30 | `right_heel` |
| 31 | `left_foot_index` |
| 32 | `right_foot_index` |

Para postura se usan landmarks de imagen: `x` e `y` se normalizan por ancho y alto; `z` es relativo al punto medio de las caderas, con escala aproximadamente comparable a `x`. Se envían `visibility` y `presence` si MediaPipe los proporciona; cada uno está entre 0 y 1, y si no está disponible se envía `null`.

## 5. Formato de solicitud WSS

Sobre JSON v1:

```json
{
  "type": "landmark_sequence",
  "schema_version": "1.0",
  "sequence_id": "id-opaco-de-captura",
  "frames": [{
    "timestamp_ms": 0,
    "hands": {
      "left": {"score": 0.98, "landmarks": [{"x": 0.5, "y": 0.5, "z": 0.0}]},
      "right": null
    },
    "pose": [{"x": 0.5, "y": 0.2, "z": 0.0, "visibility": 0.99, "presence": 0.99}]
  }]
}
```

Ejemplo abreviado: en un mensaje real una mano presente tiene 21 puntos y una postura presente, 33. `frames` lleva de 1 a 30 elementos. `timestamp_ms` es entero no negativo, relativo al comienzo de la secuencia y estrictamente creciente: cada valor debe ser mayor que el anterior. Si dos capturas producen el mismo milisegundo por resolución o redondeo, el frontend omite esa captura; no debe duplicar ni ajustar artificialmente el timestamp. `sequence_id` no contiene datos personales.

| Campo | Regla |
|---|---|
| `type`, `schema_version` | `landmark_sequence` y `1.0`; rechazar versiones no admitidas. |
| `hands.left/right` | Objeto de mano o `null` si no se detecta; el lado corresponde a la persona, no a la pantalla. |
| `score` | Confianza de handedness, número finito entre 0 y 1. |
| Mano `landmarks` | Exactamente 21 objetos `{x,y,z}`, según §3. |
| `pose` | Exactamente 33 objetos `{x,y,z,visibility,presence}` según §4, o `null`. |

Las coordenadas no se recortan ni cambian de sistema de referencia en la serialización. Se validan tipos y números finitos. No se reemplazan puntos individuales por otros índices; ausencia de detección se representa como `null` para la mano o postura completa. Para esta versión se usan landmarks de imagen, no world landmarks.

## 6. Respuesta del servidor

La respuesta conserva `sequence_id`, devuelve estado, código cuando se acepta y confianza de 0 a 1. Ejemplo:

```json
{"type":"classification_result","schema_version":"1.0","sequence_id":"id-opaco-de-captura","status":"recognized","expression_code":"ME_DUELE","expression_text":"Me duele","confidence":0.93}
```

Estados: `recognized` incluye `expression_code` y `expression_text`; `rejected` usa `null` en ambos para que la interfaz aplique RF-04. Los landmarks no se devuelven. El umbral y la confirmación siguen RF-03 (0,80 y 3 secuencias consecutivas).

Mientras faltan secuencias iguales seguidas para confirmar, el servidor responde:

```json
{"type":"validation_ack","schema_version":"1.0","sequence_id":"id-opaco-de-captura","status":"validated"}
```

Los errores llevan `type: "error"`, `code`, `message` en español, `details` y `details_truncated`:

| `code` | Motivo |
|---|---|
| `invalid_json` | El mensaje no es JSON. `sequence_id` es `null`. |
| `invalid_payload` | No cumple este contrato. `details` indica dónde, sin repetir los valores recibidos. |
| `insufficient_hands` | Menos del 80 % de los fotogramas tiene manos (RF-03). |
| `model_unavailable` | El clasificador no responde o no hay un modelo entrenado. |

## 7. Validación y privacidad

Validar versión, tipo, tamaño, cantidad de fotogramas, arreglos de longitud exacta, campos requeridos, números finitos, rangos de confianza y timestamps estrictamente crecientes. Rechazar datos inválidos sin clasificar. No aceptar NaN ni infinito. No registrar payloads ni coordenadas en logs, analítica o errores. El servidor elimina los landmarks de memoria al finalizar inferencia, incluso si falla. Las muestras de entrenamiento reguladas por RF-10 son un flujo separado.

## 8. Preparación y compatibilidad

1. Fijar y documentar la versión de MediaPipe Tasks Vision y los modelos utilizados.
2. Procesar el fotograma sin espejo. En ese caso la etiqueta `Left/Right` de MediaPipe Tasks Vision 1.3.0 ya es la mano de la persona y no se invierte; el espejo se aplica solo a la vista. Si las dos manos llegan con la misma etiqueta, la segunda ocupa el lado libre.
3. Conservar los índices de §3 y §4 y agrupar hasta 30 fotogramas con `timestamp_ms` enteros, relativos al inicio de la secuencia y estrictamente crecientes. Si dos marcas quedan iguales al convertirlas a milisegundos enteros, omitir ese fotograma.
4. Compartir entre entrenamiento e inferencia el mismo preprocesamiento (§9) y versionarlo con el modelo.
5. Un cambio de orden, sistema de coordenadas, atributos obligatorios o semántica requiere una versión incompatible nueva.

## 9. Preprocesamiento y vector de características (versión 1)

Está en `backend/app/senas/preprocesamiento.py` y lo usan por igual el entrenamiento y la inferencia. El modelo guarda la versión; si no coincide, no se carga y hay que reentrenar.

**Matriz de entrada.** Cada fotograma se convierte en 75 puntos con `x`, `y`, `z`, es decir, 225 valores. Es también el formato de `muestra_entrenamiento`:

| Valores | Contenido |
|---|---|
| 0 a 62 | Mano izquierda, 21 puntos de §3 |
| 63 a 125 | Mano derecha, 21 puntos de §3 |
| 126 a 224 | Postura, 33 puntos de §4, sin `visibility` ni `presence` |

Un punto ausente se guarda como tres ceros. Los puntos de postura con `visibility` menor que 0,5 se tratan como ausentes.

**Limpieza del seguimiento**, en este orden:

1. Se lleva la secuencia a intervalos de tiempo regulares, según `timestamp_ms`.
2. Se corrige el lado de cada mano, comparando su muñeca con las muñecas de la postura (puntos 15 y 16). Si no son visibles, se usa la posición anterior de cada mano.
3. Se descarta una mano que salta más de 1,2 anchos de hombros en un fotograma y vuelve.
4. Se interpolan los huecos de hasta 5 fotogramas. Los más largos se dejan como ausencia.
5. Se suaviza cada punto con sus vecinos (pesos 1, 2, 1).

**Características.** Se recortan los extremos sin manos y la seña se lleva a 12 pasos. En cada paso y para cada mano se calculan 19 valores: presencia (1), posición de la muñeca respecto al centro de los hombros, dividida para el ancho de hombros (2), y posición de 8 puntos (4, 5, 8, 9, 12, 16, 17 y 20) respecto a la muñeca, dividida para el tamaño de la mano (16). El vector tiene 12 × 2 × 19 = 456 valores y no depende del lugar ni de la distancia a la cámara. No usa `z`, que es menos estable. Como el contrato no incluye el tamaño del video, se asume una imagen 4:3.

**Clasificador.** Regresión logística de scikit-learn. Se rechaza un gesto si queda demasiado lejos de las muestras de la expresión más probable, aunque la probabilidad sea alta. Hacen falta al menos 5 muestras por expresión y 2 expresiones.

## 10. Fuentes técnicas

- [MediaPipe Hand Landmarker](https://developers.google.com/edge/mediapipe/solutions/vision/hand_landmarker)
- [MediaPipe Pose Landmarker](https://developers.google.com/edge/mediapipe/solutions/vision/pose_landmarker)
- [Fuente de landmarks de mano en MediaPipe](https://github.com/google-ai-edge/mediapipe/blob/master/mediapipe/tasks/python/vision/hand_landmarker.py)
- SRS Señalink revisión 1.7: §§3.1.4, RF-02, RF-03 y RNF-06.

**Pendiente de revisión del equipo:** confirmar este contrato y ajustar el preprocesamiento con muestras reales de LSEC.
