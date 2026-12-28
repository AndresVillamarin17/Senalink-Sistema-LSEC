"""Coordinación de la validación de secuencias de reconocimiento."""

from app.landmark_schemas import LandmarkSequence, ValidationAcknowledgement


def confirmar_secuencia_valida(
    sequence: LandmarkSequence,
) -> ValidationAcknowledgement:
    """Confirma validación. La inferencia se añadirá cuando exista el modelo."""
    return ValidationAcknowledgement(
        type="validation_ack",
        schema_version="1.0",
        sequence_id=sequence.sequence_id,
        status="validated",
    )
