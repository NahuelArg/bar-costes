# Despliegue en Render

La app se publica en Render como **un solo servicio** (Docker): el backend Spring Boot
sirve también el frontend React compilado. La base de datos es un PostgreSQL 16 de Render.

## Cómo sale una versión nueva

1. Se fusiona un PR en `master`.
2. Render lo detecta solo, construye la imagen con el `Dockerfile` y arranca la versión nueva.
3. Al arrancar, **Flyway aplica las migraciones nuevas** (`V8__...sql`, `V9__...sql`...).
4. Render llama a `/salud`. Solo cuando responde, manda el tráfico a la versión nueva.
   Si una migración falla, la app nueva no arranca y **la anterior sigue funcionando**.

Regla de oro: una migración ya publicada **no se edita nunca**. Si algo está mal, se arregla
con una migración nueva (Flyway comprueba el checksum de las aplicadas y no arrancaría).

## Variables de entorno del servicio

Todo está descrito en `render.yaml` (Blueprint): base de datos, servicio y variables.

| Variable | Para qué |
|---|---|
| `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD` | conexión a la BD (las rellena Render desde `render.yaml`) |
| `APP_USUARIO` / `APP_CONTRASENA` | usuario y contraseña para entrar en la app |
| `APP_CLAVE_RECORDAR` | secreto (32+ caracteres) para la cookie "recuérdame" (30 días) |
| `ANTHROPIC_API_KEY` | opcional: lectura de tickets con IA |

`SPRING_PROFILES_ACTIVE=prod` ya viene en el `Dockerfile`. Si falta alguna variable de acceso,
la app no arranca (mejor eso que quedar abierta a internet).

## En local no cambia nada

Sin el perfil `prod` la seguridad está desactivada, como antes: `mvnw spring-boot:run`
y `npm run dev` funcionan igual.

## La demo para reclutadores

Se publica en **Google Cloud Run**, no en Render, con su propia imagen (`Dockerfile.demo`) y PostgreSQL dentro del
mismo contenedor. No comparte nada con la app del bar: ni base de datos, ni contraseña, ni clave de IA.

| | App del bar | Demo |
|---|---|---|
| Perfil de Spring | `prod` | `prod,demo` |
| Dónde | Render (`render.yaml`) | Cloud Run: 1 GiB, 2 CPU, de 0 a 1 instancias |
| Datos | los reales | inventados (`src/main/resources/demo/datos-demo.sql`) |
| Usuario | variables de entorno | `demo` / `demo-bar-costes` (público) |
| Leer tickets | API de Claude | siempre el ticket de ejemplo, sin coste |

- El enlace para compartir es <https://bar-costes-786813512383.europe-west1.run.app/demo>: explica qué es y entra con un botón.
- Los datos se reinician en cada arranque y todas las noches a las 5:00. Cloud Run la apaga sin visitas, y al volver arranca limpia.
- Fusionar en `master` **no** crea la demo: hay que darla de alta una vez en Cloud Run
  (sin variables de entorno). `demo/render.yaml` queda como alternativa si algún día se pasa a Render.
- Probarla en tu PC, desde la raíz del proyecto:

```bash
docker build -f Dockerfile.demo -t bar-costes-demo .
docker run --rm -p 8080:8080 bar-costes-demo    # http://localhost:8080/demo
```
