# Bar Costes · Frontend

React + TypeScript + Vite, mobile-first. Habla con el backend Spring Boot por `/api`.

## Arrancar en desarrollo

1. Backend arrancado en `localhost:8080` (desde la raíz: `./mvnw spring-boot:run`).
2. En esta carpeta:

```bash
npm ci        # instala EXACTAMENTE las versiones de package-lock.json
npm run dev   # http://localhost:5173
```

> Usa `npm ci` y no `npm install`: algunas versiones de npm 10 fallan con
> "Cannot read properties of null (reading 'edgesOut')" al resolver dependencias desde cero.

Vite reenvía `/api/*` al backend (ver `vite.config.ts`), así que no hace falta CORS.

### Probarlo en el móvil

Con el móvil en la misma wifi, abre `http://IP-DE-TU-PC:5173`
(la IP aparece en la consola de Vite como "Network").

## Scripts

| Comando | Qué hace |
|---|---|
| `npm run dev` | Servidor de desarrollo con recarga en caliente |
| `npm test` | Tests unitarios (Vitest) |
| `npm run build` | Comprueba tipos (TypeScript) y genera `dist/` |

## Estructura

```
src/
  api/          tipos, cliente fetch y hooks de TanStack Query
  components/   piezas reutilizables (Campo, Chips, Layout, FormularioArticulo)
  lib/          funciones puras (formato, fechas, importes) + tests
  pages/        una pantalla por archivo
  config.ts     DIAS_AVISO_PRECIO y otros ajustes
  styles.css    estilos mobile-first con tokens (variables CSS)
```
