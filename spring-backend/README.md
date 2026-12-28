# SeñaLink: orquestador con Spring Boot y JPA

Este módulo recibe todas las peticiones del navegador: la API REST de negocio y el WebSocket de reconocimiento.
Accede a PostgreSQL con Spring Data JPA y ofrece las mismas rutas, mensajes y reglas que el backend de FastAPI.

```text
Navegador: cámara -> MediaPipe -> landmarks
    -> Spring Boot (API REST y WebSocket, puerto 8080)
        -> PostgreSQL mediante JPA
        -> servicio interno en Python que clasifica las señas (puerto 8001)
```

## Capas (`src/main/java/ec/edu/uce/senalink`)

| Capa | Paquetes | Qué hace |
|---|---|---|
| Presentación | `controller`, `dto`, `reconocimiento` (WebSocket) | Recibe y valida los datos, y devuelve el resultado |
| Lógica de negocio | `service`, `reconocimiento` (`ReconocimientoService`) | Aplica las reglas y coordina los casos de uso y las transacciones |
| Persistencia | `repository`, `entity` | Opera con las entidades JPA mediante repositorios y guarda los archivos en disco |
| Base de datos | PostgreSQL, con las migraciones de `backend/alembic` | Almacena la información |

Cada capa solo usa la siguiente. Los controladores no acceden a los repositorios, y las consultas y los filtros se
escriben en `repository`, no en los servicios. Los demás paquetes son comunes: `seguridad` (bcrypt, JWT, sesión y
roles), `error` (respuestas en español), `config` y `util`.

## Puesta en marcha (Windows)

Hace falta **Java 21** y la base de datos del proyecto. Maven no se instala: `mvnw.cmd` lo descarga.

1. En `backend/`, prepara la base como indica su README: `docker compose up -d db`, `alembic upgrade head` y
   `python -m scripts.crear_admin ...`.
2. En `spring-backend/`, copia la configuración y escribe en `.env` una `SECRET_KEY` de al menos 32 caracteres:

   ```powershell
   Copy-Item .env.example .env
   ```

3. Inicia el servidor y abre http://localhost:8080/health. Debe responder `{"estado":"ok"}`.

   ```powershell
   .\mvnw.cmd spring-boot:run
   ```

4. Inicia el clasificador desde `backend/`, en otra terminal. Antes hay que entrenar el modelo, como explica
   `backend/README.md`; sin él, la cámara muestra "Servicio de reconocimiento no disponible".

   ```powershell
   uvicorn app.inferencia:app --host 127.0.0.1 --port 8001
   ```

5. Inicia el frontend con `npm run dev`. Se conecta a este WebSocket sin configurar nada. Si tienes un
   `frontend/.env.local` anterior, cambia allí el puerto 8000 por 8080.

## Reglas de convivencia con `backend/`

- **La estructura de la base la cambia solo Alembic.** Spring usa `ddl-auto: validate`: comprueba que las entidades
  coinciden con las tablas y no arranca si difieren.
- Usa un solo backend a la vez para escribir datos. Comparten base, archivos (`backend/storage`) y formato de
  contraseñas. Si ambos tienen la misma `SECRET_KEY`, también comparten las sesiones.

## WebSocket `/ws/reconocimiento`

Valida cada secuencia según `docs/contratos/landmarks.md` y la clasifica solo entre las expresiones activas (RF-03).
Los landmarks se procesan en memoria: no se guardan ni se escriben en los registros.

| Respuesta | Cuándo |
|---|---|
| `validation_ack` | La expresión supera el umbral, pero faltan secuencias iguales seguidas para confirmarla |
| `classification_result`, `recognized` | Tercera secuencia seguida con la misma expresión; incluye código y texto |
| `classification_result`, `rejected` | Confianza menor que el umbral o gesto desconocido (RF-04) |
| `error` | `invalid_json`, `invalid_payload`, `insufficient_hands` o `model_unavailable` |

- El umbral (0,80) y las confirmaciones (3) se cambian en `.env` con `UMBRAL_CONFIANZA` y `CONFIRMACIONES`.
- Si el clasificador no responde, se guarda un registro `error_reconocimiento` por conexión, sin landmarks.
- Solo acepta conexiones del mismo equipo y de los orígenes de `CORS_ORIGINS`. Antes de desplegarlo falta exigir
  sesión y usar WSS.

## Pruebas

```powershell
.\mvnw.cmd package
```

Compila y ejecuta las pruebas unitarias. Las pruebas de `backend/tests` también se pueden ejecutar contra Spring para
comprobar que ambos se comportan igual. Usan la base `senalink_test`, que **se borra en cada ejecución**. Desde `backend/`:

```powershell
$env:PYTHONPATH = "../spring-backend/pruebas-contrato"
python -m pytest -p contra_spring tests ../spring-backend/pruebas-contrato --deselect tests/test_registros.py::test_error_500_se_registra_sin_el_contenido_de_la_peticion
```

La prueba excluida agrega una ruta a FastAPI; su equivalente en Java es `ManejadorErroresTest`.
