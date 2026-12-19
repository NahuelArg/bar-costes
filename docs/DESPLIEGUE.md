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
