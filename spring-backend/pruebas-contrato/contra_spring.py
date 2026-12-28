"""Ejecuta las pruebas de backend/tests contra Spring Boot, sin modificarlas.

Desde la carpeta backend/ (con requirements-dev.txt instalado y el .jar ya compilado):

    python -m pytest -p contra_spring --deselect tests/test_registros.py::test_error_500_se_registra_sin_el_contenido_de_la_peticion

con PYTHONPATH=../spring-backend/pruebas-contrato. El complemento reemplaza el cliente de pruebas de
FastAPI por un cliente HTTP y arranca el .jar con la misma base "_test", clave y carpeta de archivos.
"""
import atexit
import os
import subprocess
import time
from pathlib import Path

import fastapi.testclient
import httpx

PUERTO = os.environ.get("PUERTO_SPRING", "8089")
URL = f"http://127.0.0.1:{PUERTO}"
INFERENCIA = 8098          # las pruebas ponen ahí un clasificador simulado
_proceso = None


def arrancar() -> None:
    global _proceso
    if _proceso is not None:
        return
    from sqlalchemy.engine import make_url
    base = make_url(os.environ["DATABASE_URL"])
    if not (base.database or "").endswith("_test"):
        raise SystemExit("Las pruebas solo pueden usar una base cuyo nombre termine en _test")
    jar = next((Path(__file__).resolve().parent.parent / "target").glob("senalink-*.jar"))
    entorno = os.environ | {
        "DB_URL": f"jdbc:postgresql://{base.host}:{base.port or 5432}/{base.database}",
        "DB_USER": base.username or "", "DB_PASSWORD": base.password or "",
        "CORS_ORIGINS": "http://localhost:5173", "PORT": PUERTO,
        "INFERENCIA_URL": f"http://127.0.0.1:{INFERENCIA}", "UMBRAL_CONFIANZA": "0.80", "CONFIRMACIONES": "3"}
    _proceso = subprocess.Popen(["java", "-jar", str(jar)], env=entorno)
    atexit.register(_proceso.terminate)
    for _ in range(120):
        if _proceso.poll() is not None:
            raise SystemExit("Spring Boot no arrancó; revise el mensaje anterior")
        try:
            httpx.get(f"{URL}/health", trust_env=False)
            return
        except httpx.TransportError:
            time.sleep(0.5)
    raise SystemExit("Spring Boot tardó demasiado en arrancar")


class ClienteSpring(httpx.Client):
    def __init__(self, *_, **__):
        arrancar()
        super().__init__(base_url=URL, trust_env=False, timeout=30)


fastapi.testclient.TestClient = ClienteSpring
