"""Convierte landmarks en características comparables. Lo usan por igual el entrenamiento y la inferencia.

Una secuencia es una matriz (fotogramas, 75, 3): 21 puntos de la mano izquierda, 21 de la derecha y 33 de
postura. Los puntos ausentes son NaN. Aplanada, tiene los 225 valores por fotograma de ``muestra_entrenamiento``,
donde una mano o postura ausente se guarda con ceros.

Pasos:
1. Asignar cada mano al lado correcto, comparándola con las muñecas de la postura.
2. Descartar saltos imposibles de una mano.
3. Rellenar huecos cortos.
4. Suavizar el temblor.
5. Recortar los extremos sin manos y llevar la seña a un número fijo de pasos.
6. Expresar todo respecto a los hombros y al tamaño de la mano, para que no dependa de la distancia a la cámara.
"""
import numpy as np

VERSION = "1"

MANO, POSTURA = 21, 33
IZQUIERDA, DERECHA, CUERPO = slice(0, 21), slice(21, 42), slice(42, 75)
PUNTOS = 2 * MANO + POSTURA
DIMENSION = PUNTOS * 3                       # 225

MIN_FOTOGRAMAS_CON_MANO = 0.8                # RF-03
MAX_HUECO = 5                                # fotogramas seguidos que se rellenan (unos 0,5 s)
SALTO_MAXIMO = 1.2                           # anchos de hombros entre dos fotogramas
PASOS = 12
# El contrato v1 no incluye el tamaño del video; se asume 4:3, el formato habitual de una cámara web.
ALTO_SOBRE_ANCHO = 0.75

_HOMBROS = (42 + 11, 42 + 12)
_MUNECAS = (42 + 15, 42 + 16)                # izquierda, derecha de la persona
_VISIBILIDAD_MINIMA = 0.5
_PUNTOS_FORMA = [4, 8, 12, 16, 20, 5, 9, 17]  # puntas de los dedos y nudillos
_ANCHO_HOMBROS_TIPICO = 0.35                 # si no se ven los hombros


class SecuenciaInsuficiente(ValueError):
    """La secuencia no tiene manos en suficientes fotogramas."""


# ------------------------------------------------------------------ entrada
def desde_contrato(fotogramas) -> np.ndarray:
    """``LandmarkFrame`` del contrato v1 -> matriz con fotogramas a intervalos regulares."""
    datos = np.full((len(fotogramas), PUNTOS, 3), np.nan)
    for i, f in enumerate(fotogramas):
        for mano, donde in ((f.hands.left, IZQUIERDA), (f.hands.right, DERECHA)):
            if mano is not None:
                datos[i, donde] = [(p.x, p.y, p.z) for p in mano.landmarks]
        if f.pose is not None:
            for j, p in enumerate(f.pose):
                if p.visibility is None or p.visibility >= _VISIBILIDAD_MINIMA:
                    datos[i, 42 + j] = (p.x, p.y, p.z)
    return _a_intervalos_regulares(datos, np.array([f.timestamp_ms for f in fotogramas], dtype=float))


def desde_muestra(secuencia) -> np.ndarray:
    """Muestra guardada (fotogramas x 225) -> matriz. Los puntos con tres ceros son ausencias."""
    datos = np.asarray(secuencia, dtype=float).reshape(-1, PUNTOS, 3).copy()
    datos[(datos == 0).all(axis=2)] = np.nan
    return datos


def a_muestra(datos: np.ndarray) -> list[list[float]]:
    """Matriz -> formato de ``muestra_entrenamiento``."""
    return np.round(np.nan_to_num(datos, nan=0.0), 5).reshape(len(datos), DIMENSION).tolist()


def _a_intervalos_regulares(datos: np.ndarray, tiempos: np.ndarray) -> np.ndarray:
    """La cámara no entrega fotogramas a ritmo constante; cada instante toma el fotograma más cercano."""
    if len(datos) < 2:
        return datos
    instantes = np.linspace(tiempos[0], tiempos[-1], len(datos))
    return datos[np.abs(tiempos[None, :] - instantes[:, None]).argmin(axis=1)]


# ------------------------------------------------------------------ limpieza del seguimiento
def _presente(mano: np.ndarray) -> np.ndarray:
    return ~np.isnan(mano[:, 0, 0])


def fraccion_con_manos(datos: np.ndarray) -> float:
    return float((_presente(datos[:, IZQUIERDA]) | _presente(datos[:, DERECHA])).mean())


def _distancia(a: np.ndarray, b: np.ndarray) -> float:
    d = (a - b)[:2] * (1, ALTO_SOBRE_ANCHO)
    return float(np.hypot(*d))


def _ancho_hombros(datos: np.ndarray) -> float:
    d = (datos[:, _HOMBROS[0], :2] - datos[:, _HOMBROS[1], :2]) * (1, ALTO_SOBRE_ANCHO)
    anchos = np.hypot(d[:, 0], d[:, 1])
    if np.isnan(anchos).all():
        return _ANCHO_HOMBROS_TIPICO
    return max(float(np.nanmedian(anchos)), 0.05)


def corregir_lados(datos: np.ndarray) -> np.ndarray:
    """MediaPipe confunde a veces la mano izquierda con la derecha. La postura indica cuál es cada una;
    si no se ven las muñecas, se sigue la posición que tenía cada mano en el fotograma anterior."""
    datos = datos.copy()
    anterior = [None, None]
    for f in datos:
        manos = [f[IZQUIERDA].copy(), f[DERECHA].copy()]
        referencias = [f[_MUNECAS[k]] if not np.isnan(f[_MUNECAS[k], 0]) else None for k in (0, 1)]
        if None in [None if r is None else 1 for r in referencias]:
            referencias = anterior
        hay = [not np.isnan(m[0, 0]) for m in manos]

        if any(hay) and all(r is not None for r in referencias):
            igual = sum(_distancia(manos[k][0], referencias[k]) for k in (0, 1) if hay[k])
            cruzado = sum(_distancia(manos[k][0], referencias[1 - k]) for k in (0, 1) if hay[k])
            if cruzado < igual:
                manos.reverse()
                hay.reverse()
                f[IZQUIERDA], f[DERECHA] = manos
        anterior = [manos[k][0] if hay[k] else anterior[k] for k in (0, 1)]
    return datos


def quitar_saltos(datos: np.ndarray) -> np.ndarray:
    """Quita la mano de un fotograma si salta lejos y vuelve: es una detección falsa, no un movimiento."""
    datos = datos.copy()
    limite = SALTO_MAXIMO * _ancho_hombros(datos)
    for donde in (IZQUIERDA, DERECHA):
        indices = np.flatnonzero(_presente(datos[:, donde]))
        munecas = datos[:, donde][:, 0].copy()
        for a, b, c in zip(indices, indices[1:], indices[2:]):
            if (_distancia(munecas[a], munecas[b]) > limite and _distancia(munecas[b], munecas[c]) > limite
                    and _distancia(munecas[a], munecas[c]) <= limite):
                datos[b, donde] = np.nan
    return datos


def rellenar_huecos(datos: np.ndarray, maximo: int = MAX_HUECO) -> np.ndarray:
    """Interpola cada punto en huecos cortos. Los largos se respetan: la mano no estaba."""
    datos = datos.copy()
    for punto in range(PUNTOS):
        indices = np.flatnonzero(~np.isnan(datos[:, punto, 0]))
        for a, b in zip(indices, indices[1:]):
            if 1 < b - a <= maximo + 1:
                t = (np.arange(a + 1, b) - a)[:, None] / (b - a)
                datos[a + 1:b, punto] = datos[a, punto] * (1 - t) + datos[b, punto] * t
    return datos


def suavizar(datos: np.ndarray) -> np.ndarray:
    """Media ponderada 1-2-1 con los vecinos que existan: reduce el temblor sin retrasar el movimiento."""
    relleno = np.pad(datos, ((1, 1), (0, 0), (0, 0)), constant_values=np.nan)
    vecinos = np.stack([relleno[:-2], relleno[1:-1], relleno[2:]])
    pesos = np.array([1.0, 2.0, 1.0])[:, None, None, None] * ~np.isnan(vecinos)
    total = pesos.sum(axis=0)
    media = (np.nan_to_num(vecinos) * pesos).sum(axis=0) / np.where(total == 0, 1, total)
    return np.where(np.isnan(datos), np.nan, media)


def limpiar(datos: np.ndarray) -> np.ndarray:
    return suavizar(rellenar_huecos(quitar_saltos(corregir_lados(datos))))


# ------------------------------------------------------------------ características
def _remuestrear(datos: np.ndarray, pasos: int) -> np.ndarray:
    posiciones = np.linspace(0, len(datos) - 1, pasos)
    abajo = np.floor(posiciones).astype(int)
    arriba = np.ceil(posiciones).astype(int)
    t = (posiciones - abajo)[:, None, None]
    mezcla = datos[abajo] * (1 - t) + datos[arriba] * t
    cercano = datos[np.rint(posiciones).astype(int)]
    return np.where(np.isnan(mezcla), cercano, mezcla)


def caracteristicas(datos: np.ndarray) -> np.ndarray:
    """Vector de tamaño fijo para el clasificador."""
    if fraccion_con_manos(datos) < MIN_FOTOGRAMAS_CON_MANO:
        raise SecuenciaInsuficiente("Menos del 80 % de los fotogramas tiene manos")
    datos = limpiar(datos)
    con_mano = np.flatnonzero(_presente(datos[:, IZQUIERDA]) | _presente(datos[:, DERECHA]))
    datos = datos[con_mano[0]:con_mano[-1] + 1]

    ancho = _ancho_hombros(datos)
    hombros = datos[:, list(_HOMBROS), :2]
    if np.isnan(hombros).all():
        munecas = np.concatenate([datos[:, IZQUIERDA][:, 0, :2], datos[:, DERECHA][:, 0, :2]])
        origen = np.nanmean(munecas, axis=0)
    else:
        origen = np.nanmedian(hombros.reshape(-1, 2), axis=0)

    datos = _remuestrear(datos, PASOS)
    escala = np.array([1, ALTO_SOBRE_ANCHO])
    partes = []
    for donde in (IZQUIERDA, DERECHA):
        mano = datos[:, donde, :2]
        presente = _presente(datos[:, donde]).astype(float)[:, None]
        posicion = (mano[:, 0] - origen) * escala / ancho
        relativa = (mano - mano[:, :1]) * escala
        tamano = np.hypot(relativa[:, 9, 0], relativa[:, 9, 1])      # de la muñeca al nudillo del dedo medio
        tipico = np.nanmedian(tamano) if presente.any() else 1.0
        forma = relativa[:, _PUNTOS_FORMA] / max(float(tipico), 1e-3)
        partes += [presente, posicion, forma.reshape(PASOS, -1) / 2]
    return np.nan_to_num(np.concatenate(partes, axis=1)).ravel()
