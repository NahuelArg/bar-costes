# Bar Costes — Cost control for a real bar

> Full-stack web app that turns supplier invoices into **cost per pint, per tapa and per plate** for a small bar in Spain. Built with **Java 25 / Spring Boot 4**, **PostgreSQL**, **React 19 + TypeScript**, and the **Claude API** to read invoice photos.

**▶ [Live demo](https://bar-costes-786813512383.europe-west1.run.app/demo)** · one click to enter, all data is made up. If nobody has visited for a while, the first load can take 10–25 seconds.

Or run it yourself, no accounts or API keys needed:

```bash
docker build -f Dockerfile.demo -t bar-costes-demo .
docker run --rm -p 8080:8080 bar-costes-demo    # open http://localhost:8080/demo
```

🇪🇸 *Documentación en español para el equipo: [docs/GUIA_EQUIPO.md](docs/GUIA_EQUIPO.md)*

<p align="center">
  <img src="docs/capturas/inicio-movil.png" width="230" alt="Home screen on mobile">
  <img src="docs/capturas/revision-ticket-movil.png" width="230" alt="Reviewing an invoice read by AI">
  <img src="docs/capturas/comparador-raciones-movil.png" width="230" alt="Supplier comparison and cost per serving">
</p>
<p align="center"><em>Screenshots from the demo: all suppliers and prices are made up.</em></p>

## The problem

The bar's owners bought from several wholesalers (Makro, regional distributors) and had no idea:

- **Which supplier was actually cheaper** — a 24 × 33 cl crate and a 30 L keg can't be compared at a glance.
- **How much a single pint costs** once you account for foam, spillage and line cleaning.
- **How much a tapa costs to make**, and therefore what to charge for it.

They are not tech-savvy, so the app had to work **on a phone, with big buttons and plain Spanish**.

## What it does

| Feature | Details |
|---|---|
| 📷 **Read invoices with AI** | Photo or PDF → Claude extracts supplier, date and every line (size, net price, VAT). A **mandatory human review** screen comes before anything is saved. |
| ⚖️ **Supplier comparison** | Current price of each product at each supplier, normalized to **€/kg, €/L or €/unit**, cheapest highlighted, stale prices flagged. |
| 🍺 **Servings & waste** | Define servings (pint 50 cl, small glass 25 cl) and estimated waste %. *Example: a 50 L keg bought for €112 at 8 % waste → 92 pints at €1.22 each.* |
| 🍢 **Recipe costing** | Ingredients → cost per dish using the last price paid and each ingredient's waste, suggested menu price for a target food-cost %, and margin. |
| 🧾 **Purchases** *(API only, screens next)* | Each delivery note is stored as an AI draft, corrected by a person and then confirmed. Confirmed notes can't be edited, and confirming updates the price history in the same transaction. |
| 📦 **Catalog** | Full CRUD for products, suppliers, purchase formats, prices and servings, grouped by category. |

<p align="center">
  <img src="docs/capturas/escandallo-escritorio.png" width="720" alt="Recipe costing on desktop">
</p>

## Tech stack

**Backend:** Java 25 · Spring Boot 4.1 (Web MVC, Data JPA, Validation, Security) · Hibernate · PostgreSQL 16 · Flyway · Anthropic Java SDK
**Frontend:** React 19 · TypeScript · Vite · TanStack Query · React Router
**Testing:** JUnit 5 · AssertJ · MockMvc (integration, against real PostgreSQL) · Vitest · Playwright (manual end-to-end checks)
**Delivery:** GitHub Actions (tests and build on every PR) · Docker · Render

## Engineering highlights

Things I'd like to talk about in an interview:

- **Money done right.** All amounts are `BigDecimal`, 4 decimals internally and 2 for display, `HALF_UP`, rounded **once** at the end of each calculation. Removing VAT uses 10 intermediate decimals so a €0.60 item doesn't drift to €0.61 on the round trip — there's a test for that.
- **Ports & adapters for the AI.** Business code depends on a `LectorDocumentos` interface; Claude is just one adapter. Integration tests swap in a fake reader: **fast, free, deterministic, offline**.
- **Hexagonal purchases module.** `compras` has a plain-Java domain (no Spring or JPA annotations) with the delivery-note lifecycle, use cases around it, and adapters for web, persistence and AI.
- **Never trust the model blindly.** Claude returns **structured output** (JSON Schema), but every id it suggests is validated against the database, and VAT arithmetic is done in Java, not by the model. Nothing is persisted without a person confirming it.
- **Consistent error contract.** A global `@RestControllerAdvice` returns **RFC 9457 Problem Details** with per-field errors. `400` vs `404` vs `409` vs `422` vs `503` are used deliberately (e.g. *"supplier has 3 prices, delete them first"* → `409`). No stack traces ever leak.
- **Data integrity in depth.** Bean Validation mirrors DB `CHECK`/`UNIQUE` constraints for clear messages, and the database remains the final guard. Two people editing the same delivery note are handled with optimistic locking: the second save gets a `409` instead of overwriting the first, and there's a test for it.
- **Safe schema evolution.** 9 Flyway migrations, never edited after being applied; additive changes with defaults so existing data and older clients keep working.
- **Security.** The deployed app requires login (Spring Security, BCrypt, CSRF tokens, remember-me cookie) and refuses to start if its credentials are missing. Ownership checks on nested resources (no IDOR), secrets only via environment variables, invoice images never stored.
- **A demo that can't touch real data.** The public demo is a separate image with its own PostgreSQL inside. The nightly reset checks the database name before deleting anything, and a fake AI adapter means visitors never spend API credit.
- **Mobile-first UX for non-technical users.** 52 px touch targets, no horizontal scroll at 360 px (verified with Playwright), numbered steps, buttons that say *what's missing* instead of just being disabled, desktop sidebar layout ≥ 1000 px.

## Architecture

```mermaid
flowchart LR
    U[📱 Browser<br/>React + TS] -- JSON / multipart --> C[Spring MVC<br/>controllers]
    C --> S[Services<br/>business rules]
    S --> R[JPA repositories]
    R --> DB[(PostgreSQL<br/>Flyway)]
    C --> AP[Purchases<br/>use cases + pure domain]
    AP --> R
    AP --> P
    S --> P{{LectorDocumentos<br/>port}}
    P --> A[Claude adapter<br/>Anthropic SDK]
    A --> API[(Claude API)]
    P -.demo.-> F[Sample adapter]
```

Packages are organized **by feature**: `catalogo` (products, suppliers, formats, prices), `costes` (calculator, comparison), `elaboracion` (recipes), `lectura` (AI invoice reading), `compras` (delivery notes, hexagonal), `demo` (sample data, only in the demo image), `comun` (errors, security, clock).

## Running it locally

Prerequisites: JDK 25, PostgreSQL 16 (port `5433`, database `bar_costes`), Node 22.

```bash
./mvnw spring-boot:run            # backend on :8080 — Flyway creates the schema
cd frontend && npm ci && npm run dev   # frontend on :5173
```

Optional, for invoice reading: set `ANTHROPIC_API_KEY` as an environment variable (never in code).

```bash
./mvnw test                       # 120 backend tests (needs PostgreSQL running)
cd frontend && npm test           # 25 frontend tests
```

Full setup, API reference and conventions: **[docs/GUIA_EQUIPO.md](docs/GUIA_EQUIPO.md)**.

## Status & roadmap

In use at the bar since December 2026, deployed on Render from `master`.

Next steps:

1. Screens for the purchases module.
2. Weekly stock counts: `real consumption = opening stock + purchases − closing count`. Comparing that with recorded sales shows how much was lost or never rung up.
3. Partial till sales, and real vs. theoretical margin.
4. Automated database backups, and Testcontainers for isolated tests.

---

*Developed by [Nahuel](https://github.com/NahuelArg), with Claude as a coding assistant.*
