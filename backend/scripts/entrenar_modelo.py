"""Entrena el clasificador con las muestras guardadas y lo deja listo para usarse.

    python -m scripts.entrenar_modelo              # evalúa, entrena y guarda
    python -m scripts.entrenar_modelo --evaluar    # solo muestra los resultados

Usa las expresiones activas. El servicio de inferencia carga el modelo nuevo sin reiniciarse.
"""
import argparse
import sys
from collections import Counter

from sqlalchemy import select

from app.acciones import Accion
from app.database import SessionLocal
from app.models import EstadoModelo, Expresion, MuestraEntrenamiento
from app.security import utcnow
from app.senas import modelo as senas
from app.senas.preprocesamiento import MIN_FOTOGRAMAS_CON_MANO, desde_muestra, fraccion_con_manos
from app.services import auditoria


def main() -> int:
    parser = argparse.ArgumentParser(description="Entrenar el clasificador de señas")
    parser.add_argument("--evaluar", action="store_true", help="no guarda el modelo")
    parser.add_argument("--umbral", type=float, default=0.80, help="confianza mínima (RF-03)")
    args = parser.parse_args()

    inicio = utcnow()
    with SessionLocal() as db:
        filas = db.execute(select(Expresion.codigo, MuestraEntrenamiento.secuencia)
                           .join(MuestraEntrenamiento, MuestraEntrenamiento.expresion_id == Expresion.id)
                           .where(Expresion.activa.is_(True)).order_by(MuestraEntrenamiento.id)).all()
        activas = set(db.scalars(select(Expresion.codigo).where(Expresion.activa.is_(True))))

    muestras, codigos = [], []
    for codigo, secuencia in filas:
        datos = desde_muestra(secuencia)
        if fraccion_con_manos(datos) >= MIN_FOTOGRAMAS_CON_MANO:
            muestras.append(datos)
            codigos.append(codigo)
    if len(filas) > len(muestras):
        print(f"Se omiten {len(filas) - len(muestras)} muestra(s) con pocas manos visibles.")

    conteo = Counter(codigos)
    faltan = sorted(c for c in activas if conteo[c] < senas.MIN_MUESTRAS)
    if faltan:
        print(f"Quedan fuera por tener menos de {senas.MIN_MUESTRAS} muestras: "
              + ", ".join(f"{c} ({conteo[c]})" for c in faltan))
    pares = [(m, c) for m, c in zip(muestras, codigos) if c not in faltan]
    if len({c for _, c in pares}) < 2:
        print("Error: hacen falta al menos 2 expresiones activas con muestras suficientes.", file=sys.stderr)
        return 1
    muestras, codigos = [m for m, _ in pares], [c for _, c in pares]

    evaluacion = senas.evaluar(muestras, codigos, args.umbral)
    print(f"\nExactitud estimada: {evaluacion.exactitud:.0%} con {len(muestras)} muestras.")
    for codigo, fila in zip(evaluacion.codigos, evaluacion.confusion):
        confundida = {(evaluacion.codigos + ["rechazada"])[i]: int(n) for i, n in enumerate(fila)
                      if n and (i == len(evaluacion.codigos) or evaluacion.codigos[i] != codigo)}
        print(f"  {codigo}: {fila[evaluacion.codigos.index(codigo)]}/{fila.sum()}"
              + (f"  errores: {confundida}" if confundida else ""))
    if args.evaluar:
        return 0

    senas.ModeloSenas().entrenar(muestras, codigos).guardar()
    with SessionLocal() as db:
        estado = db.get(EstadoModelo, 1, with_for_update=True)
        cambio_despues = estado.ultima_modificacion_catalogo and estado.ultima_modificacion_catalogo > inicio
        estado.pendiente_entrenamiento = bool(cambio_despues or faltan)
        estado.version += 1
        estado.ultimo_entrenamiento = utcnow()
        auditoria.registrar(db, Accion.MODELO_ENTRENADO, entidad="estado_modelo", entidad_id=1,
                            detalle={"version": estado.version, "expresiones": len(set(codigos)),
                                     "muestras": len(muestras), "exactitud": round(evaluacion.exactitud, 3)})
        db.commit()
        print(f"\nModelo versión {estado.version} guardado en {senas.RUTA_MODELO}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
