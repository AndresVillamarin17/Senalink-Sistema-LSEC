"""WebSocket de Spring: contrato de landmarks v1, reconocimiento (RF-03), orígenes y límites."""
import json
import threading
import urllib.request
from http.server import BaseHTTPRequestHandler, HTTPServer

import pytest
from contra_spring import INFERENCIA, PUERTO, URL, arrancar
from websockets.exceptions import ConnectionClosed, InvalidStatus
from websockets.sync.client import connect

from tests.conftest import admin, client, crear_expresion, db, limpiar  # noqa: F401  (fixtures de backend/tests)

ORIGEN = "http://localhost:5173"


class Clasificador:
    """Sustituye al servicio de Python. Responde lo que indique la prueba y guarda la última petición."""

    def __init__(self):
        self.estado, self.respuesta, self.peticion = 200, {"codigo": None, "confianza": 0.1}, None

    def predice(self, codigo, confianza=0.95):
        self.estado, self.respuesta = 200, {"codigo": codigo, "confianza": confianza}


@pytest.fixture
def clasificador():
    c = Clasificador()

    class Servicio(BaseHTTPRequestHandler):
        def do_POST(self):
            c.peticion = json.loads(self.rfile.read(int(self.headers["Content-Length"])))
            cuerpo = json.dumps(c.respuesta).encode()
            self.send_response(c.estado)
            self.send_header("Content-Type", "application/json")
            self.send_header("Content-Length", str(len(cuerpo)))
            self.end_headers()
            self.wfile.write(cuerpo)

        def log_message(self, *_):
            pass

    servidor = HTTPServer(("127.0.0.1", INFERENCIA), Servicio)
    threading.Thread(target=servidor.serve_forever, daemon=True).start()
    yield c
    servidor.shutdown()
    servidor.server_close()


@pytest.fixture
def catalogo(client, admin):
    ids = [crear_expresion(client, admin, codigo, texto).json()["id"]
           for codigo, texto in (("ME_DUELE", "Me duele"), ("FIEBRE", "Tengo fiebre"))]
    return dict(zip(("ME_DUELE", "FIEBRE"), ids))


def conectar(origen=ORIGEN):
    arrancar()
    return connect(f"ws://127.0.0.1:{PUERTO}/ws/reconocimiento", origin=origen, proxy=None)


def puntos(cantidad, **extra):
    return [{"x": 0.5, "y": 1, "z": -0.1, **extra} for _ in range(cantidad)]


def fotograma(tiempo, con_mano=True):
    mano = {"score": 0.9, "landmarks": puntos(21)} if con_mano else None
    return {"timestamp_ms": tiempo, "hands": {"left": mano, "right": None},
            "pose": puntos(33, visibility=1, presence=None)}


def mensaje(fotogramas=None, **cambios):
    return {"type": "landmark_sequence", "schema_version": "1.0", "sequence_id": "abc",
            "frames": [fotograma(i * 100) for i in range(30)] if fotogramas is None else fotogramas, **cambios}


def enviar(contenido):
    with conectar() as ws:
        ws.send(contenido if isinstance(contenido, str) else json.dumps(contenido))
        return json.loads(ws.recv(timeout=10))


def pedir(ws, contenido=None):
    ws.send(json.dumps(contenido or mensaje()))
    return json.loads(ws.recv(timeout=10))


ACUSE = {"type": "validation_ack", "schema_version": "1.0", "sequence_id": "abc", "status": "validated"}
RECHAZADA = {"type": "classification_result", "schema_version": "1.0", "sequence_id": "abc", "status": "rejected",
             "expression_code": None, "expression_text": None}


def test_se_reconoce_tras_tres_secuencias_iguales(clasificador, catalogo):
    clasificador.predice("ME_DUELE", 0.93)
    with conectar() as ws:
        for _ in range(2):                                    # después de reconocer, la cuenta empieza de nuevo
            assert pedir(ws) == ACUSE
            assert pedir(ws) == ACUSE
            assert pedir(ws) == RECHAZADA | {"status": "recognized", "expression_code": "ME_DUELE",
                                             "expression_text": "Me duele", "confidence": 0.93}
    assert clasificador.peticion["secuencia"] == mensaje()
    assert sorted(clasificador.peticion["expresiones_activas"]) == ["FIEBRE", "ME_DUELE"]


def test_otra_sena_o_un_rechazo_reinician_la_cuenta(clasificador, catalogo):
    with conectar() as ws:
        for codigo, confianza in (("ME_DUELE", .9), ("ME_DUELE", .9), ("FIEBRE", .9), ("ME_DUELE", .9), ("ME_DUELE", .8)):
            clasificador.predice(codigo, confianza)
            assert pedir(ws) == ACUSE
        for codigo, confianza in (("ME_DUELE", .79), (None, .99), ("NO_EXISTE", .99)):
            clasificador.predice(codigo, confianza)
            assert pedir(ws) == RECHAZADA | {"confidence": confianza}
        clasificador.predice("ME_DUELE")
        assert pedir(ws) == ACUSE
        clasificador.estado = 422                             # el servicio no encontró manos suficientes
        assert pedir(ws)["code"] == "insufficient_hands"


def test_cada_conexion_lleva_su_propia_cuenta(clasificador, catalogo):
    clasificador.predice("ME_DUELE")
    with conectar() as a, conectar() as b:
        assert [pedir(x)["type"] for x in (a, a, b, b)] == ["validation_ack"] * 4
        assert pedir(a)["status"] == pedir(b)["status"] == "recognized"


def test_una_expresion_inactiva_no_se_reconoce(clasificador, catalogo, client, admin):
    r = client.patch(f"/api/catalogo/expresiones/{catalogo['ME_DUELE']}/estado", headers=admin, json={"activa": False})
    assert r.status_code == 200, r.text
    clasificador.predice("ME_DUELE")
    with conectar() as ws:
        assert pedir(ws)["status"] == "rejected"
    assert clasificador.peticion["expresiones_activas"] == ["FIEBRE"]


def test_sin_modelo_se_avisa_y_se_registra_una_vez(clasificador, client, admin):
    clasificador.estado = 503
    with conectar() as ws:
        for _ in range(3):
            r = pedir(ws)
            assert r["code"] == "model_unavailable" and r["message"] == "Servicio de reconocimiento no disponible"
    registros = client.get("/api/registros", headers=admin, params={"accion": "error_reconocimiento"}).json()
    assert registros["total"] == 1
    assert registros["items"][0]["detalle"] == {"tipo": "modelo_no_disponible", "motivo": "ServiceUnavailable"}


def test_sin_servicio_de_inferencia_se_avisa():
    assert enviar(mensaje())["code"] == "model_unavailable"


def _cambiado(cambio):
    m = mensaje([fotograma(0), fotograma(100)])
    cambio(m)
    return m


@pytest.mark.parametrize("cambio", [
    lambda m: m.update(type="otro"),
    lambda m: m.update(schema_version="2.0"),
    lambda m: m.update(sequence_id="  "),
    lambda m: m.update(extra=1),
    lambda m: m.pop("frames"),
    lambda m: m.update(frames=[]),
    lambda m: m.update(frames=[fotograma(i) for i in range(31)]),
    lambda m: m["frames"][1].update(timestamp_ms=0),
    lambda m: m["frames"][0].update(timestamp_ms=-1),
    lambda m: m["frames"][1].update(timestamp_ms=1.5),
    lambda m: m["frames"][0].pop("pose"),
    lambda m: m["frames"][0]["hands"].pop("right"),
    lambda m: m["frames"][0]["hands"]["left"].update(score=1.1),
    lambda m: m["frames"][0]["hands"]["left"]["landmarks"].pop(),
    lambda m: m["frames"][0]["hands"]["left"]["landmarks"][3].update(x="0.5"),
    lambda m: m["frames"][0]["hands"]["left"]["landmarks"][3].update(x=True),
    lambda m: m["frames"][0]["pose"].pop(),
    lambda m: m["frames"][0]["pose"][0].pop("presence"),
    lambda m: m["frames"][0]["pose"][0].update(visibility=-0.1),
])
def test_se_rechaza_lo_que_no_cumple_el_contrato(cambio):
    r = enviar(_cambiado(cambio))
    assert r["type"] == "error" and r["code"] == "invalid_payload" and r["details"]


def test_json_mal_formado_y_numeros_no_finitos():
    assert enviar("{mal")["code"] == "invalid_json"
    assert enviar("")["code"] == "invalid_payload" or enviar("")["code"] == "invalid_json"
    texto = json.dumps(mensaje([fotograma(0)]))
    assert enviar(texto.replace("-0.1", "NaN", 1))["type"] == "error"
    assert enviar(texto.replace("-0.1", "1e999", 1))["type"] == "error"


def test_el_error_no_repite_datos_y_limita_los_detalles():
    m = mensaje()
    for f in m["frames"]:
        f["hands"]["left"]["landmarks"][0]["x"] = "secreto"
    r = enviar(m)
    assert len(r["details"]) == 25 and r["details_truncated"] is True and "secreto" not in json.dumps(r)
    assert r["sequence_id"] == "abc" and r["details"][0]["location"] == ["frames", 0, "hands", "left", "landmarks", 0, "x"]


def test_se_exigen_manos_en_el_80_por_ciento(clasificador):
    def con(manos):
        return mensaje([fotograma(i, con_mano=i < manos) for i in range(30)])
    assert enviar(con(24))["type"] == "classification_result"
    assert enviar(con(23))["code"] == "insufficient_hands"


def test_varias_secuencias_en_la_misma_conexion(clasificador):
    with conectar() as ws:
        for texto in ("{mal", json.dumps(mensaje())):
            ws.send(texto)
            r = json.loads(ws.recv(timeout=10))
        assert r["type"] == "classification_result"


def test_origen_no_permitido():
    with pytest.raises(InvalidStatus):
        conectar("http://otro.example")


def test_mensaje_demasiado_grande_o_binario_cierra_la_conexion():
    for contenido in ("x" * 1_100_000, b"video"):
        with conectar() as ws, pytest.raises(ConnectionClosed):
            ws.send(contenido)
            ws.recv(timeout=10)


def test_cors_solo_para_el_frontend():
    arrancar()
    def preflight(origen):
        p = urllib.request.Request(f"{URL}/api/usuarios", method="OPTIONS", headers={
            "Origin": origen, "Access-Control-Request-Method": "GET", "Access-Control-Request-Headers": "authorization"})
        try:
            return urllib.request.build_opener(urllib.request.ProxyHandler({})).open(p).status
        except urllib.error.HTTPError as e:
            return e.code
    assert preflight(ORIGEN) == 200 and preflight("http://otro.example") == 403
