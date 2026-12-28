"""Servicio interno que clasifica señas. Solo lo llama Spring Boot, desde el mismo equipo.

    uvicorn app.inferencia:app --host 127.0.0.1 --port 8001

No usa la base de datos ni guarda o registra los landmarks que recibe.
"""
import threading

from fastapi import FastAPI, HTTPException, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse
from pydantic import BaseModel

from .landmark_schemas import LandmarkSequence
from .senas import modelo as senas
from .senas.preprocesamiento import SecuenciaInsuficiente, desde_contrato

app = FastAPI(title="SeñaLink: clasificador de señas", docs_url=None, redoc_url=None, openapi_url=None)

_candado = threading.Lock()
_cargado: tuple[float, senas.ModeloSenas] | None = None


class ClasificarIn(BaseModel):
    secuencia: LandmarkSequence
    expresiones_activas: list[str]


class ClasificarOut(BaseModel):
    codigo: str | None
    confianza: float


def _modelo() -> senas.ModeloSenas:
    """Carga el modelo una vez y lo vuelve a cargar cuando se reentrena."""
    global _cargado
    with _candado:
        try:
            fecha = senas.RUTA_MODELO.stat().st_mtime
            if _cargado is None or _cargado[0] != fecha:
                _cargado = (fecha, senas.ModeloSenas.cargar(senas.RUTA_MODELO))
        except FileNotFoundError:
            raise HTTPException(503, "Todavía no hay un modelo entrenado")
        except ValueError as error:
            raise HTTPException(503, str(error))
        return _cargado[1]


@app.exception_handler(RequestValidationError)
async def no_valida(request: Request, exc: RequestValidationError):
    return JSONResponse(status_code=422, content={"detail": "La secuencia no cumple el contrato"})


@app.post("/clasificar")
def clasificar(datos: ClasificarIn) -> ClasificarOut:
    try:
        p = _modelo().predecir(desde_contrato(datos.secuencia.frames), set(datos.expresiones_activas))
    except SecuenciaInsuficiente:
        raise HTTPException(422, "No hay manos en suficientes fotogramas")
    return ClasificarOut(codigo=p.codigo, confianza=round(p.confianza, 4))


@app.get("/health")
def health():
    return {"estado": "ok", "expresiones": len(_modelo().codigos)}
