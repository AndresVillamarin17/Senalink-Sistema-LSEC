"""WebSocket local para validar el contrato de landmarks."""

import ipaddress
from typing import Any

from fastapi import APIRouter, WebSocket, WebSocketDisconnect
from pydantic import ValidationError

from ..config import get_settings
from ..landmark_schemas import LandmarkSequence
from ..services import reconocimiento as servicio

router = APIRouter(tags=["Reconocimiento LSEC"])
MAX_MESSAGE_BYTES = 1_000_000
MAX_ERROR_DETAILS = 25


def _es_local(host: str | None) -> bool:
    if not host:
        return False
    if host.lower() == "localhost":
        return True
    try:
        return ipaddress.ip_address(host).is_loopback
    except ValueError:
        return False


def _sequence_id(payload: Any) -> str | None:
    if not isinstance(payload, dict):
        return None
    value = payload.get("sequence_id")
    if not isinstance(value, str):
        return None
    value = value.strip()
    return value if 1 <= len(value) <= 128 else None


def _error(code: str, message: str, sequence_id: str | None, details: list[dict[str, Any]]):
    return {
        "type": "error",
        "schema_version": "1.0",
        "sequence_id": sequence_id,
        "code": code,
        "message": message,
        "details": details[:MAX_ERROR_DETAILS],
        "details_truncated": len(details) > MAX_ERROR_DETAILS,
    }


@router.websocket("/reconocimiento")
async def reconocer(websocket: WebSocket) -> None:
    """Valida JSON y responde un acuse provisional; todavía no clasifica señas."""
    client = websocket.client
    origin = websocket.headers.get("origin")
    allowed_origins = get_settings().cors_origins
    if (
        client is None
        or not _es_local(client.host)
        or (origin is not None and origin not in allowed_origins)
    ):
        await websocket.close(
            code=1008,
            reason="El WebSocket de reconocimiento solo está habilitado para desarrollo local.",
        )
        return

    await websocket.accept()
    while True:
        try:
            incoming = await websocket.receive()
        except WebSocketDisconnect:
            return

        if incoming["type"] == "websocket.disconnect":
            return
        raw_message = incoming.get("text")
        if raw_message is None:
            await websocket.close(code=1003, reason="Se requiere un mensaje JSON de texto.")
            return
        if len(raw_message.encode("utf-8")) > MAX_MESSAGE_BYTES:
            await websocket.send_json(
                _error(
                    "message_too_large",
                    "El mensaje supera el tamaño máximo permitido.",
                    None,
                    [],
                )
            )
            del raw_message, incoming
            continue

        sequence_id = None
        try:
            sequence = LandmarkSequence.model_validate_json(raw_message)
            sequence_id = sequence.sequence_id
            response = servicio.confirmar_secuencia_valida(sequence).model_dump(mode="json")
        except ValidationError as exc:
            errors = exc.errors(
                include_url=False,
                include_context=False,
                include_input=False,
            )
            details = [
                {
                    "location": list(error["loc"]),
                    "message": error["msg"],
                    "code": error["type"],
                }
                for error in errors
            ]
            invalid_json = any(error["type"] == "json_invalid" for error in errors)
            response = _error(
                "invalid_json" if invalid_json else "invalid_payload",
                (
                    "El mensaje no contiene JSON válido."
                    if invalid_json
                    else "El mensaje no cumple el contrato de landmarks v1."
                ),
                sequence_id or _sequence_id_from_json(raw_message),
                details,
            )

        # El payload y los landmarks no se persisten ni se escriben en logs.
        del raw_message, incoming
        await websocket.send_json(response)
        del response


def _sequence_id_from_json(raw_message: str) -> str | None:
    """Extract only a safe ID for error correlation; never return input data."""
    import json

    try:
        return _sequence_id(json.loads(raw_message))
    except (json.JSONDecodeError, RecursionError):
        return None
