"""Clasificador de señas con scikit-learn (RF-03)."""
import os
from collections import Counter
from collections.abc import Collection
from dataclasses import dataclass
from pathlib import Path

import joblib
import numpy as np
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import confusion_matrix
from sklearn.model_selection import StratifiedKFold

from . import preprocesamiento as pre

RUTA_MODELO = Path(os.environ.get("MODELO_SENAS", Path(__file__).resolve().parents[2] / "models" / "senas.joblib"))
MIN_MUESTRAS = 5              # por expresión, para poder entrenar
VARIACIONES = 6               # copias alteradas de cada muestra al entrenar
# Cuánto más lejos que una muestra normal puede estar una seña antes de considerarla desconocida.
# Un seguimiento con fallos la aleja hasta unas 2 veces, así que un margen menor rechaza señas correctas.
MARGEN_DESCONOCIDA = 3.0


@dataclass
class Prediccion:
    codigo: str | None        # None: no se parece a ninguna seña entrenada
    confianza: float


@dataclass
class Evaluacion:
    exactitud: float          # aciertos sobre todas las muestras evaluadas; un rechazo cuenta como fallo
    codigos: list[str]
    confusion: np.ndarray     # filas: seña real; última columna: rechazada


def _variar(datos: np.ndarray, azar: np.random.Generator) -> np.ndarray:
    """Pequeños cambios de encuadre, inclinación, ritmo y ruido, para no depender de una sola grabación."""
    n = len(datos)
    ritmo = np.clip(np.linspace(0, n - 1, n) + azar.uniform(-1.5, 1.5) * np.sin(np.linspace(0, np.pi, n)), 0, n - 1)
    nuevo = datos[np.rint(ritmo).astype(int)].copy()
    angulo = azar.uniform(-0.12, 0.12)
    giro = np.array([[np.cos(angulo), -np.sin(angulo)], [np.sin(angulo), np.cos(angulo)]])
    centro = np.array([0.5, 0.5])
    nuevo[..., :2] = (nuevo[..., :2] - centro) @ giro.T * azar.uniform(0.9, 1.1) + centro
    return nuevo + azar.normal(0, 0.003, nuevo.shape)


class ModeloSenas:
    def __init__(self) -> None:
        self.version_preprocesamiento = pre.VERSION
        self.codigos: list[str] = []

    def entrenar(self, muestras: list[np.ndarray], codigos: list[str]) -> "ModeloSenas":
        azar = np.random.default_rng(0)
        originales = np.array([pre.caracteristicas(m) for m in muestras])
        x, y = list(originales), list(codigos)
        for muestra, codigo in zip(muestras, codigos):
            for _ in range(VARIACIONES):
                x.append(pre.caracteristicas(_variar(muestra, azar)))
                y.append(codigo)
        self._clasificador = LogisticRegression(max_iter=2000).fit(np.array(x), y)
        self.codigos = list(self._clasificador.classes_)
        self._referencias = np.array(x)
        self._etiquetas = np.array(y)
        self._limites = self._calcular_limites(originales, np.array(codigos))
        return self

    @staticmethod
    def _calcular_limites(x: np.ndarray, y: np.ndarray) -> dict[str, float]:
        """Lo lejos que está normalmente una muestra de la más parecida de su misma seña."""
        limites = {}
        for codigo in np.unique(y):
            grupo = x[y == codigo]
            distancias = np.linalg.norm(grupo[:, None] - grupo[None], axis=2)
            np.fill_diagonal(distancias, np.inf)
            limites[str(codigo)] = MARGEN_DESCONOCIDA * float(np.quantile(distancias.min(axis=1), 0.95))
        return limites

    def predecir(self, datos: np.ndarray, activas: Collection[str] | None = None) -> Prediccion:
        x = pre.caracteristicas(datos)
        probabilidades = dict(zip(self.codigos, self._clasificador.predict_proba([x])[0]))
        if activas is not None:
            probabilidades = {c: p for c, p in probabilidades.items() if c in activas}
        if not probabilidades:
            return Prediccion(None, 0.0)
        codigo = max(probabilidades, key=probabilidades.get)
        confianza = float(probabilidades[codigo])
        # Un clasificador siempre elige alguna seña. Si el gesto no se parece a sus muestras, se rechaza.
        cercania = np.linalg.norm(self._referencias[self._etiquetas == codigo] - x, axis=1).min()
        if cercania > self._limites[codigo]:
            return Prediccion(None, confianza)
        return Prediccion(codigo, confianza)

    def guardar(self, ruta: Path = RUTA_MODELO) -> None:
        ruta.parent.mkdir(parents=True, exist_ok=True)
        temporal = ruta.with_suffix(".tmp")
        joblib.dump(self, temporal)
        temporal.replace(ruta)               # quien lo esté leyendo nunca ve un archivo a medias

    @staticmethod
    def cargar(ruta: Path = RUTA_MODELO) -> "ModeloSenas":
        """Solo se cargan archivos creados por este proyecto: joblib puede ejecutar código al leer."""
        modelo = joblib.load(ruta)
        if not isinstance(modelo, ModeloSenas) or modelo.version_preprocesamiento != pre.VERSION:
            raise ValueError("El modelo se entrenó con otra versión del preprocesamiento; vuelva a entrenarlo")
        return modelo


def evaluar(muestras: list[np.ndarray], codigos: list[str], umbral: float) -> Evaluacion:
    """Validación cruzada: cada muestra se prueba con un modelo que no la vio."""
    y = np.array(codigos)
    partes = min(5, min(Counter(codigos).values()))
    resultado = np.empty(len(y), dtype=object)
    for entrena, prueba in StratifiedKFold(partes, shuffle=True, random_state=0).split(np.zeros(len(y)), y):
        modelo = ModeloSenas().entrenar([muestras[i] for i in entrena], list(y[entrena]))
        for i in prueba:
            p = modelo.predecir(muestras[i])
            resultado[i] = p.codigo if p.codigo and p.confianza >= umbral else "(rechazada)"
    nombres = sorted(set(codigos))
    return Evaluacion(float((resultado == y).mean()), nombres,
                      confusion_matrix(y.astype(str), resultado.astype(str), labels=[*nombres, "(rechazada)"])[:-1])
