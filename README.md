# Bar Costes

Control de costes para el bar: precios por proveedor, comparador, raciones y merma,
escandallos de recetas y lectura de tickets/facturas con IA.

- **Backend:** Spring Boot + PostgreSQL (puerto 5433, base `bar_costes`). Arranque: `./mvnw spring-boot:run`
- **Frontend:** React + Vite en `frontend/` (ver `frontend/README.md`).

## Lectura de tickets con IA (Claude)

La pantalla «Leer un ticket con foto» envía la foto o el PDF a la API de Claude, que
devuelve los productos y precios; se revisan en pantalla antes de guardar nada.

Necesita una clave de API de Anthropic (console.anthropic.com, pago por uso). Se lee de
la variable de entorno `ANTHROPIC_API_KEY`; **nunca la pongas en el código ni en
`application.properties`**.

- IntelliJ: *Run → Edit Configurations → Environment variables* → `ANTHROPIC_API_KEY=...`
- Git Bash: `export ANTHROPIC_API_KEY=...` antes de `./mvnw spring-boot:run`

Sin clave, la app funciona igual y esa pantalla muestra un aviso.
Modelo configurable en `app.ia.modelo` (por defecto `claude-opus-5-5`).

Privacidad: las imágenes se envían a la API de Anthropic para leerlas; la app no guarda
ni la imagen ni los datos del cliente que aparezcan en ella.
