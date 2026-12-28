"""Graba muestras de una seña con la cámara de este equipo y las guarda para entrenar (RF-10).

    pip install -r requirements-captura.txt
    python -m scripts.capturar_muestras --expresion ME_DUELE --usuario admin@uce.edu.ec --cantidad 20

La expresión debe existir en el catálogo. Solo se guardan los puntos numéricos: el video nunca se escribe en disco.
Pulse ESPACIO para grabar cada muestra y ESC para salir.
"""
import argparse
import sys
import time
from pathlib import Path

import cv2
import mediapipe as mp
from mediapipe.tasks.python import BaseOptions, vision
from sqlalchemy import select

from app.database import SessionLocal
from app.deps import Actor
from app.landmark_schemas import LandmarkFrame
from app.models import Expresion, RolUsuario, Usuario
from app.schemas import MuestraCrear
from app.senas.preprocesamiento import MIN_FOTOGRAMAS_CON_MANO, a_muestra, desde_contrato, fraccion_con_manos
from app.services import catalogo

MODELOS = Path(__file__).resolve().parents[2] / "frontend" / "public" / "models"
FOTOGRAMAS, INTERVALO_MS = 30, 100            # igual que el navegador
VENTANA = "SenaLink: captura de muestras"


class Detector:
    """Los mismos modelos y opciones que usa el navegador."""

    def __init__(self) -> None:
        def base(nombre: str) -> BaseOptions:
            # Se lee como bytes porque MediaPipe falla en Windows con rutas que tienen tildes.
            return BaseOptions(model_asset_buffer=(MODELOS / nombre).read_bytes())
        self._manos = vision.HandLandmarker.create_from_options(vision.HandLandmarkerOptions(
            base_options=base("hand_landmarker.task"), running_mode=vision.RunningMode.VIDEO, num_hands=2))
        self._postura = vision.PoseLandmarker.create_from_options(vision.PoseLandmarkerOptions(
            base_options=base("pose_landmarker_lite.task"), running_mode=vision.RunningMode.VIDEO))

    def cerrar(self) -> None:
        self._manos.close()
        self._postura.close()

    def detectar(self, imagen, ms: int) -> dict:
        """Fotograma con la forma del contrato v1 (sin timestamp)."""
        entrada = mp.Image(image_format=mp.ImageFormat.SRGB, data=cv2.cvtColor(imagen, cv2.COLOR_BGR2RGB))
        manos = self._manos.detect_for_video(entrada, ms)
        postura = self._postura.detect_for_video(entrada, ms)
        lados = {"left": None, "right": None}
        for puntos, clase in zip(manos.hand_landmarks, manos.handedness):
            lado = clase[0].category_name.lower()                               # mano de la persona, sin espejo
            if lados[lado] is not None:
                lado = "left" if lado == "right" else "right"                   # dos manos con la misma etiqueta
            lados[lado] = {"score": min(clase[0].score, 1.0), "landmarks": [{"x": p.x, "y": p.y, "z": p.z} for p in puntos]}
        cuerpo = None
        if postura.pose_landmarks:
            cuerpo = [{"x": p.x, "y": p.y, "z": p.z, "visibility": p.visibility, "presence": p.presence}
                      for p in postura.pose_landmarks[0]]
        return {"hands": lados, "pose": cuerpo}


def _dibujar(imagen, fotograma: dict, texto: str):
    vista = cv2.flip(imagen, 1)
    alto, ancho = vista.shape[:2]
    for mano in fotograma["hands"].values():
        for p in mano["landmarks"] if mano else []:
            cv2.circle(vista, (int((1 - p["x"]) * ancho), int(p["y"] * alto)), 4, (91, 130, 233), -1)
    cv2.rectangle(vista, (0, 0), (ancho, 36), (143, 75, 36), -1)
    cv2.putText(vista, texto, (10, 25), cv2.FONT_HERSHEY_SIMPLEX, 0.6, (255, 255, 255), 2)
    return vista


def _guardar(expresion_id: int, actor: Actor, fotogramas: list[LandmarkFrame]) -> str:
    datos = desde_contrato(fotogramas)
    if fraccion_con_manos(datos) < MIN_FOTOGRAMAS_CON_MANO:
        return "Repita: no se vieron las manos todo el tiempo"
    with SessionLocal() as db:
        catalogo.agregar_muestra(db, expresion_id, MuestraCrear(secuencia=a_muestra(datos)), actor)
    return ""


def main() -> int:
    parser = argparse.ArgumentParser(description="Grabar muestras de una seña")
    parser.add_argument("--expresion", required=True, help="código en el catálogo, por ejemplo ME_DUELE")
    parser.add_argument("--usuario", required=True, help="administrador que registra las muestras")
    parser.add_argument("--cantidad", type=int, default=20)
    parser.add_argument("--camara", type=int, default=0)
    args = parser.parse_args()

    with SessionLocal() as db:
        expresion_id = db.scalar(select(Expresion.id).where(Expresion.codigo == args.expresion.strip().upper()))
        usuario = db.scalar(select(Usuario).where(Usuario.usuario == args.usuario.strip().lower(),
                                                  Usuario.rol == RolUsuario.ADMINISTRADOR, Usuario.activo.is_(True)))
    if expresion_id is None or usuario is None:
        print("Error: la expresión no existe o el usuario no es un administrador activo.", file=sys.stderr)
        return 1

    camara = cv2.VideoCapture(args.camara)
    if not camara.isOpened():
        print("Error: no se pudo abrir la cámara.", file=sys.stderr)
        return 1
    actor = Actor(usuario=usuario, sesion=None, ip=None)
    detector = Detector()
    inicio = time.monotonic()
    guardadas, aviso, grabando, desde, fotogramas = 0, "", False, 0, []
    try:
        while guardadas < args.cantidad:
            leido, imagen = camara.read()
            if not leido:
                print("Error: la cámara dejó de enviar imágenes.", file=sys.stderr)
                return 1
            ms = int((time.monotonic() - inicio) * 1000)
            fotograma = detector.detectar(imagen, ms)

            if grabando:
                if not fotogramas:
                    hay_mano = any(fotograma["hands"].values())
                    desde = ms if hay_mano else desde
                if (fotogramas or hay_mano) and (
                        not fotogramas or ms - desde - fotogramas[-1].timestamp_ms >= INTERVALO_MS):
                    fotogramas.append(LandmarkFrame(timestamp_ms=ms - desde, **fotograma))
                if len(fotogramas) == FOTOGRAMAS:
                    aviso = _guardar(expresion_id, actor, fotogramas)
                    guardadas += not aviso
                    grabando, fotogramas = False, []

            estado = f"GRABANDO {len(fotogramas)}/{FOTOGRAMAS}" if grabando else aviso or "ESPACIO: grabar   ESC: salir"
            cv2.imshow(VENTANA, _dibujar(imagen, fotograma, f"{args.expresion} {guardadas}/{args.cantidad}  {estado}"))
            tecla = cv2.waitKey(1) & 0xFF
            if tecla == 27:
                break
            if tecla == 32 and not grabando:
                grabando, aviso, fotogramas = True, "", []
    finally:
        camara.release()
        detector.cerrar()
        cv2.destroyAllWindows()
    print(f"Se guardaron {guardadas} muestras de {args.expresion}.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
