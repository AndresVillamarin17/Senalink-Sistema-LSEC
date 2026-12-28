"""Seguimiento y clasificación de señas (RF-02, RF-03).

No accede a la base de datos ni a usuarios (RNF-08): recibe landmarks y devuelve un código con su probabilidad.
El entrenamiento y la inferencia comparten ``preprocesamiento``; su versión se guarda con el modelo.
"""
