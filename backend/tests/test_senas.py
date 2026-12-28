"""RF-02 y RF-03: limpieza del seguimiento y clasificación, con señas sintéticas (no son LSEC real)."""
import copy

import numpy as np
import pytest
from starlette.testclient import TestClient  # siempre el de Python: Spring no ofrece esta ruta

from app import inferencia
from app.landmark_schemas import LandmarkSequence
from app.senas import preprocesamiento as pre
from app.senas.modelo import ModeloSenas, evaluar

T = np.linspace(0, 1, 30)
# Recorrido de la muñeca derecha respecto al centro del cuerpo y apertura de los dedos
SENAS = {
    "CIRCULO": (lambda t: (-.15 + .08 * np.cos(6.28 * t), .15 + .08 * np.sin(6.28 * t)), lambda t: 1.0),
    "SUBIR": (lambda t: (-.15, .35 - .35 * t), lambda t: 1.0),
    "SUBIR_PUNO": (lambda t: (-.15, .35 - .35 * t), lambda t: 0.35),
    "LADO": (lambda t: (-.3 + .35 * t, .1), lambda t: 1.0),
}


def _mano(x, y, apertura, escala):
    puntos = [(x, y)]
    for dedo in range(5):
        angulo = np.pi * (0.3 + 0.1 * dedo)
        for k in range(1, 5):
            largo = escala * (0.05 + 0.02 * (k - 1) * apertura)
            puntos.append((x + largo * np.cos(angulo), y - largo * np.sin(angulo)))
    return puntos


def grabar(sena, azar, desconocida=None):
    """Una persona en un lugar, distancia y ritmo al azar. Devuelve el mensaje del contrato v1."""
    ruta, apertura = desconocida or SENAS[sena]
    cx, cy, e = azar.uniform(.42, .58), azar.uniform(.35, .5), azar.uniform(.75, 1.2)
    ritmo = azar.uniform(.85, 1.2)
    fotogramas = []
    for i, t in enumerate(T):
        dx, dy = ruta(min(t ** ritmo, 1))
        x, y = cx + e * dx, cy + e * dy
        mano = [{"x": a + azar.normal(0, .002), "y": b + azar.normal(0, .002), "z": 0.0}
                for a, b in _mano(x, y, apertura(t), e)]
        pose = [{"x": cx, "y": cy, "z": 0.0, "visibility": 0.9, "presence": 0.9} for _ in range(33)]
        for j, (px, py) in {11: (cx + .15 * e, cy), 12: (cx - .15 * e, cy), 15: (cx + .2 * e, cy + .5 * e), 16: (x, y)}.items():
            pose[j] |= {"x": px, "y": py}
        fotogramas.append({"timestamp_ms": i * 100, "hands": {"left": None, "right": {"score": .9, "landmarks": mano}},
                           "pose": pose})
    return {"type": "landmark_sequence", "schema_version": "1.0", "sequence_id": "s", "frames": fotogramas}


def matriz(mensaje):
    return pre.desde_contrato(LandmarkSequence.model_validate(mensaje).frames)


def ensuciar(mensaje, azar):
    """Los fallos habituales del seguimiento: lados cambiados, manos perdidas, saltos y temblor."""
    m = copy.deepcopy(mensaje)
    for i in azar.choice(np.arange(1, 29), 8, replace=False):
        manos = m["frames"][i]["hands"]
        manos["left"], manos["right"] = manos["right"], manos["left"]
    for i in azar.choice(np.arange(3, 27), 4, replace=False):
        m["frames"][i]["hands"] = {"left": None, "right": None}
    for f in m["frames"]:
        for mano in f["hands"].values():
            for p in mano["landmarks"] if mano else []:
                p["x"] += azar.normal(0, .006)
                p["y"] += azar.normal(0, .006)
    return m


@pytest.fixture(scope="module")
def datos():
    azar = np.random.default_rng(1)
    codigos = [c for c in SENAS for _ in range(10)]
    return [matriz(grabar(c, azar)) for c in codigos], codigos


@pytest.fixture(scope="module")
def modelo(datos):
    return ModeloSenas().entrenar(*datos)


def test_el_lado_de_la_mano_se_corrige_con_la_postura():
    azar = np.random.default_rng(2)
    original = grabar("CIRCULO", azar)
    cambiado = copy.deepcopy(original)
    for f in cambiado["frames"][5:15]:
        f["hands"] = {"left": f["hands"]["right"], "right": None}
    corregido = pre.corregir_lados(matriz(cambiado))
    np.testing.assert_allclose(corregido, matriz(original))


def test_se_rellenan_huecos_cortos_pero_no_los_largos():
    d = matriz(grabar("SUBIR", np.random.default_rng(3)))
    corto, largo = d.copy(), d.copy()
    corto[10:13, pre.DERECHA] = np.nan
    largo[10:20, pre.DERECHA] = np.nan
    np.testing.assert_allclose(pre.rellenar_huecos(corto)[:, pre.DERECHA], d[:, pre.DERECHA], atol=.02)
    assert np.isnan(pre.rellenar_huecos(largo)[10:20, pre.DERECHA]).all()


def test_se_descarta_una_deteccion_que_salta_y_vuelve():
    d = matriz(grabar("SUBIR", np.random.default_rng(4)))
    d[12, pre.DERECHA, 0] += 0.6
    limpio = pre.limpiar(d)
    assert np.abs(np.diff(limpio[:, 21, 0])).max() < 0.05


def test_no_importa_la_distancia_ni_la_posicion_ante_la_camara():
    d = matriz(grabar("CIRCULO", np.random.default_rng(5)))
    lejos = d.copy()
    lejos[..., :2] = lejos[..., :2] * 0.6 + 0.1
    np.testing.assert_allclose(pre.caracteristicas(d), pre.caracteristicas(lejos), atol=1e-6)


def test_la_muestra_guardada_da_las_mismas_caracteristicas():
    d = matriz(ensuciar(grabar("LADO", np.random.default_rng(6)), np.random.default_rng(6)))
    muestra = pre.a_muestra(d)
    assert len(muestra) == 30 and all(len(f) == 225 for f in muestra)
    np.testing.assert_allclose(pre.caracteristicas(pre.desde_muestra(muestra)), pre.caracteristicas(d), atol=2e-3)


def test_menos_del_80_por_ciento_con_manos_no_se_clasifica():
    d = matriz(grabar("SUBIR", np.random.default_rng(7)))
    d[:7, :42] = np.nan
    with pytest.raises(pre.SecuenciaInsuficiente):
        pre.caracteristicas(d)


def test_reconoce_senas_nuevas_aunque_el_seguimiento_falle(modelo):
    azar = np.random.default_rng(8)
    casos = [(c, modelo.predecir(matriz(ensuciar(grabar(c, azar), azar)))) for c in SENAS for _ in range(10)]
    assert all(p.codigo in (c, None) for c, p in casos)                                 # nunca la seña equivocada
    assert np.mean([p.codigo == c and p.confianza >= .8 for c, p in casos]) >= .85


def test_un_gesto_desconocido_se_rechaza(modelo):
    azar = np.random.default_rng(9)
    quieta = (lambda t: (.1, .5), lambda t: 0.35)
    zigzag = (lambda t: (-.1 + .12 * np.sin(25 * t), -.2), lambda t: 1.0)
    for gesto in (quieta, zigzag):
        for _ in range(5):
            assert modelo.predecir(matriz(grabar("", azar, desconocida=gesto))).codigo is None


def test_solo_clasifica_entre_las_expresiones_activas(modelo):
    d = matriz(grabar("SUBIR", np.random.default_rng(10)))
    assert modelo.predecir(d).codigo == "SUBIR"
    p = modelo.predecir(d, activas={"LADO", "CIRCULO"})
    assert p.codigo is None or p.confianza < .8
    assert modelo.predecir(d, activas=set()).codigo is None


def test_evaluacion_cruzada(datos):
    e = evaluar(*datos, umbral=.8)
    assert e.exactitud >= .8 and e.confusion.shape == (4, 5) and e.confusion.sum() == 40


def test_servicio_de_inferencia(modelo, tmp_path, monkeypatch):
    ruta = tmp_path / "senas.joblib"
    monkeypatch.setattr(inferencia.senas, "RUTA_MODELO", ruta)
    monkeypatch.setattr(inferencia, "_cargado", None)
    cuerpo = {"secuencia": grabar("LADO", np.random.default_rng(11)), "expresiones_activas": list(SENAS)}
    with TestClient(inferencia.app) as c:
        assert c.post("/clasificar", json=cuerpo).status_code == 503                    # todavía sin modelo
        modelo.guardar(ruta)
        r = c.post("/clasificar", json=cuerpo)
        assert r.status_code == 200 and r.json()["codigo"] == "LADO" and r.json()["confianza"] >= .8
        malo = c.post("/clasificar", json={"secuencia": {"x": "secreto"}, "expresiones_activas": []})
        assert malo.status_code == 422 and "secreto" not in malo.text
