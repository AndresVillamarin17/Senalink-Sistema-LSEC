"""Esquemas del contrato de landmarks que viaja por WebSocket."""

from typing import Annotated, Literal

from pydantic import (
    BaseModel,
    BeforeValidator,
    ConfigDict,
    Field,
    StrictInt,
    StringConstraints,
    model_validator,
)


class ContractModel(BaseModel):
    model_config = ConfigDict(extra="forbid")


def _json_number(value: object) -> float:
    # JSON.stringify puede representar un valor JS como entero (p. ej. 0.0 -> 0).
    # Aceptamos números JSON, pero rechazamos booleanos y cadenas.
    if isinstance(value, bool) or not isinstance(value, (int, float)):
        raise ValueError("Se requiere un valor numérico.")
    return float(value)


JsonNumber = Annotated[float, BeforeValidator(_json_number), Field(allow_inf_nan=False)]
FiniteCoordinate = JsonNumber
Confidence = Annotated[
    JsonNumber,
    Field(ge=0.0, le=1.0, allow_inf_nan=False),
]
TimestampMs = Annotated[StrictInt, Field(ge=0)]
SequenceId = Annotated[
    str,
    StringConstraints(strip_whitespace=True, strict=True, min_length=1, max_length=128),
]


class HandLandmark(ContractModel):
    x: FiniteCoordinate
    y: FiniteCoordinate
    z: FiniteCoordinate


HandLandmarks = Annotated[list[HandLandmark], Field(min_length=21, max_length=21)]


class HandData(ContractModel):
    score: Confidence
    landmarks: HandLandmarks


class HandsBySide(ContractModel):
    left: HandData | None
    right: HandData | None


class PoseLandmark(ContractModel):
    x: FiniteCoordinate
    y: FiniteCoordinate
    z: FiniteCoordinate
    visibility: Confidence | None
    presence: Confidence | None


PoseLandmarks = Annotated[list[PoseLandmark], Field(min_length=33, max_length=33)]


class LandmarkFrame(ContractModel):
    timestamp_ms: TimestampMs
    hands: HandsBySide
    pose: PoseLandmarks | None


Frames = Annotated[list[LandmarkFrame], Field(min_length=1, max_length=30)]


class LandmarkSequence(ContractModel):
    type: Literal["landmark_sequence"]
    schema_version: Literal["1.0"]
    sequence_id: SequenceId
    frames: Frames

    @model_validator(mode="after")
    def timestamps_are_strictly_increasing(self) -> "LandmarkSequence":
        timestamps = [frame.timestamp_ms for frame in self.frames]
        if any(current <= previous for previous, current in zip(timestamps, timestamps[1:])):
            raise ValueError("Los timestamps deben ser estrictamente crecientes.")
        return self


class ValidationAcknowledgement(ContractModel):
    """Acuse temporal de desarrollo; no afirma que se haya reconocido una seña."""

    type: Literal["validation_ack"]
    schema_version: Literal["1.0"]
    sequence_id: SequenceId
    status: Literal["validated"]


class RecognitionError(ContractModel):
    type: Literal["error"]
    schema_version: Literal["1.0"]
    sequence_id: SequenceId | None
    code: str
    message: str
    details: list[dict[str, object]]
    details_truncated: bool
