# Bitácora — lo que he construido y aprendido

Documento personal: qué hice, por qué lo decidí así, qué salió mal y qué aprendí.
Sirve para repasar antes de una entrevista y para no repetir errores.

---

## 1. El proyecto en una frase

> Una app web para que un bar sepa **cuánto le cuesta cada caña, pintxo y plato**, comparando proveedores, y que lea las facturas con IA a partir de una foto.

**Cómo contarlo en 30 segundos (*elevator pitch*):**
"Los dueños de un bar compraban a varios proveedores sin saber quién era más barato ni cuánto les costaba una caña. Hice una app web *mobile-first* con Spring Boot, PostgreSQL y React, que normaliza precios a €/kg o €/L, calcula el coste por ración teniendo en cuenta la merma, hace escandallos de platos y lee las facturas con la API de Claude, siempre con revisión humana antes de guardar."

---

## 2. Cómo fue creciendo (por iteraciones)

| # | Iteración | Qué añadió |
|---|---|---|
| 1 | Catálogo base | Productos, proveedores, artículos, precios; validación y errores JSON (400/404/409) |
| 2 | Comparador | Precio vigente, unidad base, coste por kg/L/unidad, el más barato marcado, `Clock` inyectable |
| 3 | Frontend React | Comparador, alta rápida en 3 toques, catálogo; *mobile-first* a 360 px |
| 4 | Raciones y merma | Cañas por barril y coste real por ración (migración V3) |
| 5 | Escandallos | Recetas con ingredientes, precio sugerido y margen (V4); refactor `PreciosVigentes` |
| 6 | CRUD completo | GET/PUT/DELETE de todo, reglas de borrado con 409, historial de precios |
| 7 | UX para no técnicos | Español llano, todo con IVA, pantalla de inicio, ayudas, vista de escritorio |
| 8 | IA | Leer tickets y facturas con Claude: salida estructurada, revisión humana, confirmación transaccional |
| 9 | Organización | Categorías de producto (V5), secciones plegables, pantallas en bloques numerados |
| 10 | Comprar por kilo, gastar por unidades | «De 1 kg salen 25» por producto (V10): coste de cada unidad en recetas y comparador |

---

## 3. Decisiones técnicas y por qué

| Decisión | Alternativa descartada | Por qué |
|---|---|---|
| `BigDecimal` para dinero | `double` | `0.1 + 0.2 != 0.3` en binario. En costes no se admiten errores de céntimos. |
| Redondear **una vez** al final | Redondear en cada paso | Los redondeos intermedios se acumulan (*compounding rounding error*). |
| `LocalDate` para fechas de precio | `java.util.Date` | `Date` es un instante con zona horaria: el 1 de diciembre puede convertirse en el 30 de noviembre. |
| `Clock` inyectable | `LocalDate.now()` | Tests deterministas y zona horaria explícita (`Europe/Madrid`). |
| DTOs `record` | Devolver entidades | Evita `LazyInitializationException`, desacopla la API de la base de datos y permite elegir qué se expone. |
| `@EntityGraph` / `join fetch` | Carga perezosa sin más | Evita el problema N+1 (101 consultas en vez de 1). |
| Flyway + `ddl-auto=validate` | `ddl-auto=update` | El esquema se versiona como código, y si la entidad no cuadra con la tabla, la app no arranca. |
| Precio guardado **con IVA** | Guardar la base sin IVA | Es lo que escriben los usuarios (el total del ticket). Guardarlo como base hacía que el IVA se sumara dos veces. |
| Margen = carta − coste con IVA | Beneficio fiscal real | Lo pidió el cliente: tiene que cuadrar con lo que ven en pantalla. |
| Puerto/adaptador para la IA | Llamar al SDK desde el servicio | Tests gratis y sin red, y cambiar de proveedor de IA solo toca una clase. |
| Revisión humana obligatoria | Guardar lo que diga la IA | Una foto borrosa confunde un 1 con un 7, y un precio mal apuntado tiene coste. |
| Proxy de Vite | CORS en el backend | Mismo origen en desarrollo, cero configuración. |
| TanStack Query | `useEffect` + `fetch` a mano | Caché, estados de carga y error e invalidación tras cada cambio. |
| Categorías fijas (enum) | Categorías editables | Nadie tiene que mantenerlas y la IA puede asignarlas sola. |

---

## 4. Errores que cometí (o encontré) y lo que aprendí

Esta es la parte más valiosa para una entrevista: **"cuéntame un bug difícil"**.

| Bug | Causa | Lección |
|---|---|---|
| El proyecto no compilaba en Linux | `ProductoRepository.Java` con J mayúscula; Maven solo compila `*.java` | Windows y Mac no distinguen mayúsculas en nombres de archivo; Linux y la integración continua sí. |
| **El IVA se sumaba dos veces** | La app trataba el importe como base sin IVA, pero los usuarios escribían el total del ticket | El significado de un dato es parte del contrato. Hay que documentarlo en la entidad, el DTO y la API. |
| Crear un artículo **recargaba la página** y no lo guardaba | Un `<form>` dentro de otro `<form>`: el navegador enviaba el de fuera | No anidar formularios. React lo avisa en la consola del navegador (F12). |
| Borrar un producto usado en una receta daba **500** | Hibernate detectaba el problema en memoria (`TransientPropertyValueException`) antes de que la base de datos lanzara su error, y mi `catch` solo esperaba el de la base de datos | No confiar en que "la base de datos se quejará": validar la regla de negocio de forma explícita antes. |
| "18.50" escrito con punto se guardaba como **1850** | Quitaba los puntos pensando que eran separadores de miles | Al convertir texto a número, decidir **un** separador decimal y no adivinar. |
| Regex inválida con 0 decimales | Se generaba `\d{1,0}` | Probar los casos límite (0, vacío, negativo). |
| Un test fallaba con 409 al día siguiente | Los tests usan la base de datos de desarrollo y ya existía "Pintxo de jamón" | Los tests no deben depender de los datos existentes. Solución de fondo: Testcontainers. |
| El test de "todo o nada" no veía el *rollback* | La transacción del servicio se unía a la del test (propagación `REQUIRED`) | Para probar un *rollback* real: `@Transactional(propagation = NOT_SUPPORTED)`. |
| El push se hizo con un test fallando | El comando encadenaba el push tras un `grep`, no tras Maven | Condicionar el push al **código de salida** de los tests. |
| `toISOString()` daba el día anterior | Devuelve la fecha en UTC | En Madrid, entre medianoche y la 1:00 (las 2:00 en verano), UTC todavía es "ayer". Usar la fecha local. |
| `export` no funcionaba en Windows | Era PowerShell, no bash | PowerShell: `$env:VARIABLE = "valor"`. |
| Mensaje "inténtalo de nuevo" sin saldo en la API | Todos los errores daban el mismo mensaje | Cada error debe decir **qué hacer**: sin saldo, reintentar no sirve. |
| Pegué una clave de API en un chat | — | **Una clave escrita en cualquier sitio está comprometida: se revoca y se crea otra.** Solo en variables de entorno. |

---

## 5. Conceptos aprendidos (glosario español ↔ inglés)

**Backend**
- Inyección de dependencias por constructor (*constructor injection*)
- Capa de servicio, repositorio, DTO (*service layer, repository pattern, Data Transfer Object*)
- Validación de beans (*Bean Validation*): `@NotNull`, `@Positive`, `@Digits`, `@Valid` en cascada
- Manejador global de excepciones (*global exception handler*), Problem Details (RFC 9457)
- Carga perezosa, problema N+1, grafo de entidades (*lazy loading, N+1 problem, entity graph*)
- Detección de cambios de Hibernate (*dirty checking*): no hace falta llamar a `save()` para un `UPDATE`
- Transacciones, *rollback*, propagación (`REQUIRED`, `NOT_SUPPORTED`)
- Condición de carrera (*race condition*) y restricción `UNIQUE` como garantía
- Idempotencia (*idempotency*): repetir la operación no duplica nada
- IDOR (*Insecure Direct Object Reference*): comprobar que el hijo pertenece al padre
- Migraciones inmutables (Flyway), cambios compatibles hacia atrás (*backward compatible*)
- Puertos y adaptadores (*ports & adapters / hexagonal*), inversión de dependencias (la D de SOLID)
- Funciones puras (*pure functions*) y la pirámide de tests (*test pyramid*)
- Dobles de prueba (*test doubles*): `@TestBean`, lectores falsos
- Pruebas de mutación (*mutation testing*): romper el código a propósito para ver si los tests fallan
- TDD: rojo → verde

**IA**
- Salida estructurada con JSON Schema (*structured outputs*)
- Instrucciones del sistema (*system prompt*), coste por *tokens*
- Persona en el bucle (*human-in-the-loop*)
- Modelo de respaldo ante rechazos (*fallbacks*), errores tipados del SDK

**Frontend**
- *Mobile-first*, *media queries* con `min-width`, zona del pulgar (*thumb zone*)
- Estado del servidor frente a estado de la interfaz (*server state vs UI state*), invalidación de caché
- Inputs controlados (*controlled inputs*), estado derivado (*derived state*)
- Componentes genéricos `<T>`, *render props*, composición
- Accesibilidad (*a11y*): `aria-*`, `<label>`, `<details>`, `role="alert"`
- Internacionalización (*i18n*): separar el dato de su presentación

---

## 6. Preparación de entrevista (método STAR)

**"Cuéntame un proyecto del que estés orgulloso."**
- **Situación:** un bar sin control de costes y dueños poco técnicos.
- **Tarea:** saber el coste real por caña y por plato, y facilitar al máximo la entrada de datos.
- **Acción:** API REST en Spring Boot con reglas de negocio probadas (redondeo, IVA, merma), frontend *mobile-first* y lectura de facturas con IA con revisión humana.
- **Resultado:** de apuntar precios uno a uno a una foto por factura; costes por caña y por plato visibles al momento.

**"¿Un bug difícil?"** → El del IVA sumado dos veces (un fallo de **significado de los datos**, no de código) o el del formulario anidado que recargaba la página.

**"¿Cómo garantizas la calidad?"** → Pirámide de tests (unitarios para los cálculos, integración contra PostgreSQL real), pruebas de mutación, comprobaciones en navegador a 360 px, y push solo con todo en verde.

**"¿Cómo usas la IA de forma responsable?"** → Salida estructurada, validación de todo lo que devuelve, aritmética en Java y nunca guardar sin confirmación humana.

---

## 7. Siguientes pasos

- [ ] Autenticación con Spring Security (**imprescindible antes de publicarla**)
- [ ] Despliegue: un solo `.jar` con el frontend dentro, HTTPS
- [ ] Copias de seguridad automáticas de PostgreSQL
- [ ] Testcontainers y CI con GitHub Actions
- [ ] Impedir duplicados y fusionar proveedores
- [ ] Editar la cantidad de un ingrediente
- [ ] Merma por formato de compra
- [ ] Gráfico de evolución de precios
- [ ] Clasificar con IA los productos sin categoría
