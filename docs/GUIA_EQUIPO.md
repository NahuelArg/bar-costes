# Guía del equipo — Bar Costes

Todo lo necesario para arrancar el proyecto, entender cómo está montado y añadir cosas sin romper nada.
Si algo de esta guía no coincide con el código, **manda el código**: avísalo y actualiza la guía.

**Índice:** [1. Arrancar en 10 minutos](#1-arrancar-en-10-minutos) · [2. Mapa del proyecto](#2-mapa-del-proyecto) · [3. Modelo de datos](#3-modelo-de-datos) · [4. Reglas de negocio](#4-reglas-de-negocio-lo-que-no-es-obvio) · [5. API](#5-api) · [6. Lectura de tickets con IA](#6-lectura-de-tickets-con-ia) · [7. Tests](#7-tests) · [8. Convenciones](#8-convenciones) · [9. Cómo añadir una funcionalidad](#9-cómo-añadir-una-funcionalidad) · [10. Problemas conocidos y pendientes](#10-problemas-conocidos-y-pendientes)

---

## 1. Arrancar en 10 minutos

### Requisitos

| Herramienta | Versión | Nota |
|---|---|---|
| JDK | 25 | El `pom.xml` lo exige |
| PostgreSQL | 16 | Puerto **5433**, base `bar_costes`, usuario `postgres` / `dev` (ver `application.properties`) |
| Node.js | 22 | Con npm 10 usa **`npm ci`**, no `npm install` (ver §10) |

### Pasos

```bash
# 1. Base de datos (una sola vez)
psql -h localhost -p 5433 -U postgres -c "CREATE DATABASE bar_costes"

# 2. Backend → http://localhost:8080  (Flyway crea las tablas solo)
./mvnw spring-boot:run          # Windows: .\mvnw.cmd spring-boot:run

# 3. Frontend → http://localhost:5173
cd frontend
npm ci
npm run dev
```

Abre `http://localhost:5173`. Vite reenvía `/api/*` al backend (proxy en `frontend/vite.config.ts`), así que **no hace falta CORS** en desarrollo.

**Probar en el móvil:** con el móvil en la misma wifi, abre la dirección "Network" que muestra Vite (`http://192.168.x.x:5173`).

### Opcional: lectura de tickets con IA

Necesita una clave de la API de Anthropic en la variable de entorno `ANTHROPIC_API_KEY`. **Nunca** en el código ni en `application.properties`.

- IntelliJ: *Run → Edit Configurations → Environment variables*
- PowerShell: `$env:ANTHROPIC_API_KEY = "..."` (en la misma ventana donde arrancas)
- Git Bash: `export ANTHROPIC_API_KEY=...`

Sin clave la app funciona igual; esa pantalla muestra un aviso.

---

## 2. Mapa del proyecto

```
bar-costes/
├── src/main/java/com/barcostes/bar_costes/
│   ├── catalogo/      Productos, proveedores, artículos (formatos), precios, raciones, tipos de IVA
│   ├── costes/        CalculadoraCostes (funciones puras), PreciosVigentes, comparador
│   ├── elaboracion/   Recetas (elaboraciones), ingredientes, escandallo
│   ├── lectura/       Lectura de tickets con IA (puerto + adaptador Claude), confirmación
│   └── comun/         Manejo global de errores, excepciones, reloj (Clock)
├── src/main/resources/
│   ├── application.properties
│   └── db/migration/  V1…V5 (Flyway)
├── src/test/java/     Tests unitarios e integración
├── frontend/src/
│   ├── api/           Tipos, cliente fetch, hooks de TanStack Query
│   ├── components/    Piezas reutilizables (Campo, Chips, GruposPlegables, Bloque, Editable…)
│   ├── lib/           Funciones puras: formato, textos en español, fechas, imagen (+ tests)
│   ├── pages/         Una pantalla por archivo
│   └── styles.css     Estilos mobile-first con variables CSS
└── docs/              Esta guía, capturas y bitácora
```

### Capas del backend

```mermaid
flowchart LR
    Controller -- "DTO Request (record + @Valid)" --> Service
    Service -- entidades --> Repository
    Repository --> BD[(PostgreSQL)]
    Service -- "DTO Response (record)" --> Controller
    Service -.excepciones de negocio.-> Handler[GlobalExceptionHandler]
    Handler -.ProblemDetail JSON.-> Cliente
```

- **Controller**: solo HTTP ↔ Java. Sin lógica, sin try/catch.
- **Service**: reglas de negocio y `@Transactional`. Lanza excepciones de negocio (`ConflictoException`, `ReferenciaInvalidaException`…).
- **Repository**: Spring Data JPA. Consultas con `@EntityGraph` o `join fetch` para evitar N+1.
- **Entidades**: sin setters; se cambian con métodos de negocio (`actualizar(...)`, `cambiarMerma(...)`).
- **DTOs**: `record` de Java. Nunca se devuelven entidades por la API.

---

## 3. Modelo de datos

```mermaid
erDiagram
    TIPO_IVA ||--o{ PRODUCTO : "IVA de compra"
    PRODUCTO ||--o{ ARTICULO : "se compra en"
    PRODUCTO ||--o{ RACION : "se sirve en"
    ARTICULO ||--o{ PRECIO : tiene
    PROVEEDOR ||--o{ PRECIO : ofrece
    ELABORACION ||--o{ INGREDIENTE : lleva
    PRODUCTO ||--o{ INGREDIENTE : "se usa como"
    TIPO_IVA ||--o{ ELABORACION : "IVA de venta"

    PRODUCTO {
        string nombre
        string categoria
        decimal merma_porcentaje
    }
    ARTICULO {
        string formato
        int unidades_por_formato
        decimal contenido_por_unidad
        string unidad_medida
    }
    PRECIO {
        date fecha
        decimal importe "CON IVA"
    }
    RACION {
        string nombre
        decimal cantidad
        string unidad_medida
    }
    ELABORACION {
        string nombre
        decimal precio_venta
        decimal food_cost_objetivo
    }
    INGREDIENTE {
        decimal cantidad
        string unidad_medida
    }
```

| Concepto | Qué es | Ejemplo |
|---|---|---|
| **Producto** | Lo que se usa en el bar | Cerveza tirada, Jamón serrano |
| **Artículo** (en la app: *formato de compra*) | Cómo se compra un producto | Barril 1 × 50 L, Caja 24 × 330 ml |
| **Precio** | Lo pagado por un artículo en un proveedor en una fecha | 110,00 € el 23/11 en Makro |
| **Ración** | Cómo se sirve | Caña 500 ml, Zurito 350 ml, Loncha 10 g |
| **Elaboración** (en la app: *receta*) | Lo que se prepara y se vende | Pintxo de jamón |

Migraciones: V1 catálogo · V2 tipos de IVA (4/10/21) · V3 raciones y merma · V4 elaboraciones · V5 categoría de producto.

---

## 4. Reglas de negocio (lo que no es obvio)

1. **`precio.importe` es CON IVA.** Es lo que pone el ticket. El comparador obtiene el coste sin IVA *quitándolo* (`CalculadoraCostes.quitarIva`). La interfaz **solo muestra cifras con IVA** (decisión del cliente).
2. **Precio vigente** = el de fecha más reciente con `fecha <= hoy`, por cada par (artículo, proveedor). Un precio futuro no aplica todavía. Lógica en `PreciosVigentes`, compartida por el comparador y el escandallo.
3. **"Hoy"** sale de un `Clock` inyectable con zona `Europe/Madrid` (`app.zona-horaria`), nunca de `LocalDate.now()` a secas. En los tests se fija con `@TestBean`.
4. **Unidad base:** KG y G → KG; L y ML → L; UNID → UNID. Solo se comparan costes de la misma unidad base.
5. **Redondeo:** `BigDecimal`, 4 decimales internos y 2 al mostrar, `HALF_UP`, **una sola vez al final**. Quitar el IVA usa 10 decimales intermedios.
6. **Merma** (% estimado por producto): cantidad útil = cantidad × (1 − merma). Raciones completas = útil / ración (truncado). Coste por ración = importe × ración / útil (proporcional, no "importe / raciones enteras").
7. **Escandallo:** cada ingrediente usa el precio vigente **más barato** en su unidad base y aplica la merma del producto. Si a algún ingrediente le falta precio, `completo = false`: el coste se queda corto y la app lo avisa.
8. **Margen de una receta** = precio de carta (con IVA) − coste de ingredientes (con IVA). Es una resta simple a propósito, para que cuadre con lo que se ve (decisión del cliente). *Food cost* = coste / precio de carta.
9. **Reglas de borrado** (409 con el motivo si no se cumple):

   | Borrar | No se puede si… | Se borra con él |
   |---|---|---|
   | Precio | — | — |
   | Artículo | tiene precios | — |
   | Proveedor | tiene precios | — |
   | Producto | tiene artículos o se usa en una receta | sus raciones |
   | Receta | — | sus ingredientes |

10. **Duplicados:** las altas desde un ticket **reutilizan** el proveedor o producto con el mismo nombre (sin distinguir mayúsculas). El alta manual de productos y proveedores todavía no lo impide (ver §10).

---

## 5. API

Base: `http://localhost:8080`. JSON en ambos sentidos. Fechas `AAAA-MM-DD`.

### Endpoints

| Recurso | Métodos |
|---|---|
| `/api/tipos-iva` | GET |
| `/api/productos` | GET, POST · `/{id}`: GET, PUT, DELETE · `/{id}/merma`: PUT · `/{id}/comparador`: GET |
| `/api/productos/{id}/raciones` | GET, POST · `/{idRacion}`: GET, PUT, DELETE |
| `/api/proveedores` | GET, POST · `/{id}`: GET, PUT, DELETE |
| `/api/articulos` | GET, POST · `/{id}`: GET, PUT, DELETE |
| `/api/precios` | GET (`?idArticulo=&idProveedor=`, opcionales), POST · `/{id}`: GET, PUT, DELETE |
| `/api/elaboraciones` | GET, POST · `/{id}`: GET, PUT, DELETE · `/{id}/escandallo`: GET · `/{id}/ingredientes`: POST · `/{id}/ingredientes/{idIngrediente}`: DELETE |
| `/api/lecturas` | POST (multipart, campo `archivo`) → lo leído, **sin guardar** |
| `/api/lecturas/confirmar` | POST → guarda lo revisado en una transacción |

### Códigos de estado

| Código | Cuándo |
|---|---|
| 200 / 201 / 204 | OK / creado (con cabecera `Location`) / borrado |
| 400 | Validación, JSON ilegible, id inexistente **en el cuerpo**, archivo no válido |
| 404 | Id inexistente **en la URL**, o recurso hijo de otro padre (protección IDOR) |
| 409 | Duplicado (mismo precio, misma ración…) o borrado con dependencias |
| 413 | Archivo demasiado grande |
| 422 | La IA no ha podido leer el documento |
| 503 | IA sin configurar, sin saldo, sin conexión… (el mensaje dice qué hacer) |

### Formato de error ([RFC 9457](https://www.rfc-editor.org/rfc/rfc9457))

```json
{
  "title": "Datos no válidos",
  "status": 400,
  "detail": "La petición contiene 1 error(es) de validación",
  "instance": "/api/precios",
  "errores": [{ "campo": "importe", "mensaje": "debe ser mayor o igual que 0" }]
}
```

### Ejemplo de uso completo

```bash
curl -X POST localhost:8080/api/productos -H "Content-Type: application/json" \
  -d '{"nombre":"Cerveza tirada","idTipoIva":3,"categoria":"CERVEZAS"}'
curl -X POST localhost:8080/api/articulos -H "Content-Type: application/json" \
  -d '{"idProducto":1,"formato":"Barril","unidadesPorFormato":1,"contenidoPorUnidad":50,"unidadMedida":"L"}'
curl -X POST localhost:8080/api/precios -H "Content-Type: application/json" \
  -d '{"idArticulo":1,"idProveedor":1,"fecha":"2026-12-01","importe":110.00}'
curl localhost:8080/api/productos/1/comparador
```

---

## 6. Lectura de tickets con IA

```mermaid
sequenceDiagram
    actor U as Usuario
    participant F as Frontend
    participant L as LecturaService
    participant C as ClaudeLectorDocumentos
    participant A as API de Claude
    U->>F: Foto o PDF
    F->>F: Reduce la foto (máx. 2000 px, JPEG)
    F->>L: POST /api/lecturas
    L->>C: leer(archivo, tipo, catálogo actual)
    C->>A: imagen + instrucciones + esquema JSON
    A-->>C: JSON (salida estructurada)
    C-->>L: LecturaIa
    L->>L: Valida ids, calcula importe con IVA
    L-->>F: Lectura (no guarda nada)
    U->>F: Revisa y corrige
    F->>L: POST /api/lecturas/confirmar
    L->>L: Transacción: proveedor, productos, formatos, precios
```

- **Puerto/adaptador:** `LectorDocumentos` (interfaz) ← `ClaudeLectorDocumentos` (única clase que conoce Claude). En los tests se sustituye por un lector falso.
- **Instrucciones** (`ClaudeLectorDocumentos.INSTRUCCIONES`) escritas a partir de albaranes reales: precio neto + IVA por línea, productos al peso, tamaño en la descripción, no inventar lo que no aparece, ignorar datos del cliente.
- **Esquema** en `EsquemaLectura`. La lista de categorías se genera desde el enum `CategoriaProducto`.
- **Modelo:** `app.ia.modelo` (por defecto `claude-opus-5-5`), con modelo de respaldo gestionado por la API (`fallbacksDefault`). Coste aproximado: **unos 3 céntimos por ticket**; se registra en el log (*tokens* de entrada y salida).
- **Privacidad:** no se guarda la imagen ni los datos del cliente que aparecen en ella.

---

## 7. Tests

```bash
./mvnw test              # backend: 68 tests (necesita PostgreSQL arrancado)
cd frontend && npm test  # frontend: 25 tests (Vitest, funciones puras)
```

| Tipo | Dónde | Qué prueba |
|---|---|---|
| Unitarios | `CalculadoraCostesTest`, `MensajesErrorIaTest`, `lib/*.test.ts` | Cálculos, redondeo, IVA, formatos, textos |
| Integración | `*ApiIntegrationTest` | HTTP → controlador → servicio → PostgreSQL → JSON (MockMvc) |

**Importante:**
- Los tests de integración **usan la base de datos de desarrollo** y hacen *rollback* al terminar (`@Transactional`). Usa **nombres únicos** (sufijo aleatorio) cuando haya restricciones `UNIQUE`, o fallarán si existen datos con ese nombre.
- Para probar un *rollback* de verdad, el test no debe ir dentro de la transacción del test: usa `@Transactional(propagation = NOT_SUPPORTED)`. Ver `LecturaApiIntegrationTest`.
- "Hoy" se fija con `@TestBean Clock` para que los tests no dependan del día.
- La IA nunca se llama en los tests: `@TestBean LectorDocumentos` con un lector falso.

---

## 8. Convenciones

- **Idioma:** dominio y código en español (`Producto`, `precioVigente`). Términos técnicos estándar en inglés (`Controller`, `Repository`).
- **Comentarios:** explican el **porqué** y el concepto (con su nombre en inglés). No describen lo obvio.
- **Dinero:** siempre `BigDecimal`, construido desde `String`, nunca desde `double`. En el frontend, el texto que escribe el usuario se convierte con `parsearImporte` (acepta coma decimal).
- **Migraciones:** una nueva por cambio (`V6__...sql`). **Nunca editar una ya aplicada.** Cambios aditivos con `DEFAULT` para no romper datos existentes.
- **Validación:** en el DTO (`@NotNull`, `@Positive`, `@Digits`…), replicando los `CHECK` de la base de datos. La base de datos sigue siendo la última barrera.
- **Errores:** lanza excepciones de negocio desde el servicio. Nada de try/catch en los controladores.
- **Frontend:** textos visibles en `lib/textos.ts` (unidades, fechas, categorías). Estado del servidor con TanStack Query; tras editar o borrar se invalida la caché.
- **Commits:** en español, en imperativo, con un título corto y un cuerpo que explique el porqué. **Solo se hace push si pasan todos los tests.**

---

## 9. Cómo añadir una funcionalidad

Checklist (ejemplo: añadir "notas" a un proveedor):

1. [ ] Migración nueva `V6__notas_proveedor.sql` (`ALTER TABLE ... ADD COLUMN ...`).
2. [ ] Campo en la entidad y en su método `actualizar(...)`.
3. [ ] Campo en el `*Request` (con validaciones) y en el `*Response`.
4. [ ] Servicio: usar el campo nuevo al crear y al actualizar.
5. [ ] Test de integración del caso feliz y de un error.
6. [ ] Frontend: `api/types.ts` (TypeScript señalará después cada sitio que falte), formulario y listado.
7. [ ] `./mvnw test`, `npm test` y `npm run build` en verde.
8. [ ] Probar en el móvil a 360 px: sin scroll horizontal.

---

## 10. Problemas conocidos y pendientes

| Tema | Estado |
|---|---|
| **Sin autenticación** | Cualquiera que llegue a la app puede ver, cambiar o borrar todo. **Imprescindible antes de exponerla fuera de la red local.** |
| Despliegue | Solo en local. Pendiente: frontend dentro de Spring Boot en un solo `.jar`, HTTPS. |
| Copias de seguridad | Ninguna. Pendiente: `pg_dump` diario. |
| Duplicados en altas manuales | Productos y proveedores pueden repetirse. Pendiente: `UNIQUE` y opción de fusionar. |
| Tests en la BD de desarrollo | Pendiente: Testcontainers. |
| CI | Pendiente: GitHub Actions. |
| npm 10 | `npm install` falla con "Cannot read properties of null (reading 'edgesOut')". Usa `npm ci`. |
| `mvnw` en Linux/Mac | Necesita permiso de ejecución: `git update-index --chmod=+x mvnw`. |
| Ingredientes | No se puede editar la cantidad: hay que quitarlo y volver a añadirlo. |
| Merma | Es por producto, no por formato (la pieza y el loncheado de jamón comparten merma). |
