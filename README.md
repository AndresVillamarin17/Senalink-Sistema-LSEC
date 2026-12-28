# Señalink - Sistema Web de Comunicación Bidireccional en LSEC

**Universidad Central del Ecuador (UCE)**

---

## Descripción del Proyecto

**Señalink** es un sistema web diseñado para mejorar la accesibilidad y eliminar las barreras de comunicación en los procesos de atención médica entre personas con discapacidad auditiva usuarias de la **Lengua de Señas Ecuatoriana (LSEC)** y el personal médico/administrativo del **Hospital del Día de la Universidad Central del Ecuador**.

| | |
| :--- | :--- |
| **Universidad** | Universidad Central del Ecuador (UCE) |
| **Beneficiario** | Hospital del Día - UCE |
| **Metodología de Desarrollo** | Scrum (Semestre Oct 2026 – Feb 2027) |

## Características Principales

- **LSEC a texto y voz:** la cámara sigue manos, brazos y torso, y el sistema reconoce las expresiones entrenadas para mostrarlas como texto y leerlas en voz alta.
- **Respuesta del personal al paciente:** el mensaje del personal se muestra en la pantalla del paciente. La representación visual en LSEC está en desarrollo.
- **Frases rápidas:** mensajes frecuentes para agilizar la atención.
- **Privacidad:** el video se procesa en el navegador y no se envía al servidor; solo viajan los puntos detectados (*landmarks*).

## Estado Actual (27 de diciembre de 2026)

| Componente | Estado |
| :--- | :--- |
| Captura con cámara y seguimiento con MediaPipe | Funciona |
| Orquestador Spring Boot con JPA (API REST y WebSocket) | Funciona |
| Grabación de muestras, entrenamiento y clasificador | Listo para usar |
| Modelo con señas LSEC reales | Pendiente: faltan las muestras |
| Inicio de sesión del frontend | Demostrativo, sin conectar a la API |
| Catálogo y respuesta visual en el frontend | Pendientes de conectar |

### Últimos cambios

- Se incorpora `spring-backend/` como orquestador, organizado en capas de presentación, lógica de negocio, persistencia y base de datos.
- El navegador extrae los *landmarks* con MediaPipe y los envía por WebSocket.
- Se agregan el preprocesamiento de secuencias, los scripts de captura y entrenamiento, y el servicio clasificador en Python.
- La cámara muestra los puntos detectados y el estado del reconocimiento.
- Se publica el SRS en su revisión 1.7.

## Arquitectura

```mermaid
flowchart LR
    A[Navegador: React y MediaPipe] -->|API REST y WebSocket :8080| B[Spring Boot]
    B -->|JPA| C[(PostgreSQL)]
    B -->|secuencias :8001| D[Clasificador en Python]
```

La estructura de la base de datos se administra con las migraciones de Alembic (`backend/alembic`).

## Tecnologías

| Capa | Herramientas |
| :--- | :--- |
| Frontend | React 19, Vite, MediaPipe Tasks Vision |
| Servidor | Java 21, Spring Boot 4.2, Spring Data JPA |
| Reconocimiento y migraciones | Python, FastAPI, scikit-learn, SQLAlchemy, Alembic |
| Base de datos | PostgreSQL |

## Puesta en Marcha

Requisitos: Java 21, Python 3.11 o superior, Node.js y PostgreSQL 16 o superior.

1. **Base de datos:** prepárala y crea el administrador como indica [`backend/README.md`](backend/README.md).
2. **Spring Boot:** copia `.env.example` como `.env`, define `SECRET_KEY` y ejecuta `.\mvnw.cmd spring-boot:run` ([guía](spring-backend/README.md)).
3. **Frontend:** descarga los dos modelos de MediaPipe y ejecuta `npm install` y `npm run dev` ([guía](frontend/README.md)).
4. **Reconocimiento:** graba muestras, entrena el modelo e inicia el clasificador (sección 6 de [`backend/README.md`](backend/README.md)).

## Estructura del Repositorio

```text
Senalink-Sistema-LSEC/
├── docs/            # SRS, diagramas, contratos y documentos del proyecto
├── frontend/        # Interfaz web y captura con cámara
├── spring-backend/  # Orquestador Spring Boot con JPA
└── backend/         # Migraciones, API en FastAPI y clasificador de señas
```

## Equipo de Desarrollo (Roles y Módulos)

| Integrante | Rol / Módulo Principal | Rama de Trabajo |
| :--- | :--- | :--- |
| **Andres** | Backend, APIs, Servidor de Aplicaciones y Modelos IA | `backend` |
| **Daniela** | Frontend, Diseño UI/UX Accesible y Captura Multimedia | `frontend` |
| **Jonathan** | Arquitectura de Base de Datos y Gestión de Datos | `database` |

## Planificación Scrum (Cronograma)

El proyecto se gestiona mediante **8 Sprints de 2 semanas**:

| Sprint | Periodo | Objetivo | Estado |
| :---: | :--- | :--- | :--- |
| **1** | 12 Oct – 25 Oct 2026 | Levantamiento de requisitos y documento SRS | Completado |
| **2** | 26 Oct – 08 Nov 2026 | Diagramas de Casos de Uso y Diagrama Funcional | Completado |
| **3** | 09 Nov – 22 Nov 2026 | Diagramas de Secuencia y arquitectura base | Completado |
| **4** | 23 Nov – 06 Dic 2026 | Desarrollo núcleo (BD, APIs base y vistas principales) | Completado |
| **5** | 07 Dic – 20 Dic 2026 | Módulo de reconocimiento de señas (LSEC → Texto) | En curso |
| **6** | 21 Dic – 03 Ene 2027 | Procesamiento de voz y respuesta visual (Voz → Visual) | Pendiente |
| **7** | 04 Ene – 17 Ene 2027 | Integración bidireccional en tiempo real y flujo médico | Pendiente |
| **8** | 18 Ene – 31 Ene 2027 | Pruebas de usabilidad, precisión y despliegue final | Pendiente |
