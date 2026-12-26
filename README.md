# KopiNusa — Smart F&B POS & AI Back-Office

[![CI](https://github.com/edo6661/fnb-pos/actions/workflows/ci.yml/badge.svg)](https://github.com/edo6661/fnb-pos/actions/workflows/ci.yml)
[![Live Demo](https://img.shields.io/badge/Live%20Demo-pos.edawg.my.id-C93B2B?style=flat)](https://pos.edawg.my.id/)
[![Java 25](https://img.shields.io/badge/Java-25%20LTS-ED8B00?logo=openjdk&logoColor=white)](backend/pom.xml)
[![Vue 3.5](https://img.shields.io/badge/Vue-3.5-4FC08D?logo=vuedotjs&logoColor=white)](frontend/package.json)
[![License: Proprietary](https://img.shields.io/badge/License-Proprietary%20%7C%20Licensing%20Available-64748b)](LICENSE)

**Live Demo:** [https://pos.edawg.my.id/](https://pos.edawg.my.id/) *(1-Click Quick-Login across Cashier & Owner roles · automated daily `03:00 WIB` reset)*

**KopiNusa** is a full-stack, multi-branch **Food & Beverage Point of Sale (POS)** and **AI Store Manager Copilot** engineered for cafes and casual dining operations. It pairs a high-speed front-of-house counter (visual table map, menu modifiers, smart SQL cross-sell, Cash & simulated QRIS checkout, `58mm`/`80mm` thermal receipts) with strict financial integrity (whole-integer Rupiah PB1 & Service Charge math, blind shift cash reconciliation, Supervisor PIN-gated voids, immutable stock mutation ledgers, webhook idempotency logging) and an owner-only **LangGraph AI Copilot** backed by `sqlglot` read-only SQL guardrails.

---

## Screenshots

> Captured from the application showcase. Demo data seeds 30 days of relative `Asia/Jakarta` (WIB) history and resets daily at `03:00 WIB`.

| Landing Page & Interactive Receipt | POS Counter & Modifiers |
| :---: | :---: |
| ![Landing Page](docs/screenshots/01-landing-page.png) | ![POS Counter](docs/screenshots/02-pos-counter.png) |

| Visual Table Map (`OPEN_BILL`) | Owner Profit & Margin Dashboard |
| :---: | :---: |
| ![Table Map](docs/screenshots/03-table-map.png) | ![Owner Dashboard](docs/screenshots/04-owner-dashboard.png) |

| QRIS Webhook & Idempotency Inspector | LangGraph AI Store Manager Copilot |
| :---: | :---: |
| ![Webhook Inspector](docs/screenshots/05-webhooks-inspector.png) | ![AI Copilot](docs/screenshots/06-ai-copilot.png) |

---

## Tech Stack

| Layer | Technologies |
| :--- | :--- |
| **Backend API** | Java 25 LTS (toolchain 21+), Spring Boot 4.2, Spring Security (Stateless JWT via JJWT 0.13), Spring Data JPA, Flyway, SpringDoc OpenAPI 3.2, Apache POI (`.xlsx`), OpenPDF (`.pdf`), JUnit 5 & Mockito |
| **Frontend Web** | Node.js 26 LTS, Vite 8, Vue 3.5 (`<script setup lang="ts">`), TypeScript, Pinia 4, Vue Router 5, TanStack Vue Query, Axios, VeeValidate + Zod, `vue-i18n` 11 (`id` / `en`), Tailwind CSS 4, Reka UI / shadcn-vue, `@lucide/vue`, ECharts 6, Playwright |
| **Database** | PostgreSQL 19 (`Asia/Jakarta` / WIB timezone enforced, Flyway versioned migrations, read-only AI role `kopinusa_ai_ro`) |
| **AI Service** | Python 3.14 (`uv`), FastAPI, Pydantic v2, LangGraph, LangChain, Google Gemini (`langchain-google-genai`), SQLAlchemy 2.0, `sqlglot`, Ruff, Mypy, pytest |
| **Infrastructure** | Docker & Docker Compose, Nginx reverse proxy (SPA fallback, `/api/*` & `/swagger-ui` proxy, gzip, immutable asset cache), GitHub Actions CI/CD |

---

## System Architecture

```mermaid
flowchart LR
    subgraph Client["Web Browser (Vue 3.5 + TypeScript + Vite 8)"]
        UI["POS Counter, Table Map & Owner Back-Office<br/>(Pinia + TanStack Query + ECharts + vue-i18n)"]
    end

    subgraph Edge["Nginx Reverse Proxy (:3000 / :80)"]
        NGX["Static SPA + /api/* & /swagger-ui Proxy"]
    end

    subgraph Core["Spring Boot 4.2 Clean Architecture API (:8080)"]
        SEC["delivery/http<br/>(Spring Security, JJWT, RBAC, BranchGuard)"]
        UC["usecase<br/>(@Transactional POS, Shift, Void, Inventory, Analytics, AI Gateway)"]
        DOM["domain<br/>(Pure Tax/Rounding Calculators & Interfaces)"]
        REPO["repository<br/>(JPA Adapters, Flyway, Media Uploads)"]
    end

    subgraph AI["Python AI Service (:8001)"]
        FAPI["FastAPI + Shared Secret Guard"]
        LG["LangGraph Pipeline<br/>(Router -> SQL Gen -> Guardrail -> Formatter)"]
        GLOT["sqlglot AST Validator<br/>(SELECT-only + branch_id)"]
    end

    subgraph DB["PostgreSQL 19 (Asia/Jakarta WIB)"]
        PG[("Operational & Ledger Tables")]
        PGRO[("Read-Only Role<br/>(kopinusa_ai_ro)")]
    end

    LLM["Google Gemini API<br/>(with Deterministic Fallback)"]

    UI -->|"HTTPS / JSON"| NGX
    NGX -->|"/api/v1/* & /swagger-ui"| SEC
    SEC --> UC --> DOM
    UC --> REPO --> PG
    UC -->|"/copilot/chat (X-AI-Secret + branch_id)"| FAPI
    FAPI --> LG --> GLOT
    LG <-->|"Read-Only SQL"| PGRO
    PGRO -.-> PG
    LG <-->|"Structured Prompts"| LLM
```

### End-to-End POS & AI Workflow

```mermaid
flowchart LR
    A["1. Open Shift & Table Map<br/>(Opening Cash + AVAILABLE/OCCUPIED)"] --> B["2. Order & Modifiers<br/>(Dine-In +5% Service / Take-Away + 10% PB1)"]
    B --> C["3. Cash or QRIS Checkout<br/>(HMAC-SHA256 + UUID Idempotency)"]
    C --> D["4. Atomic Settlement<br/>(PAID -> Stock SALE Ledger + Thermal Receipt)"]
    D --> E["5. Shift Close & Void Guard<br/>(Supervisor PIN 1234 + Blind Cash Variance)"]
    E --> F["6. Owner Profit Analytics<br/>(WIB HPP/COGS, ECharts, Excel/PDF Export)"]
    F --> G["7. LangGraph AI Copilot<br/>(sqlglot SELECT-only + HITL Action Cards)"]
```

---

## Key Engineering Highlights

- **Whole-Integer Rupiah & Tax Engine (`Asia/Jakarta` WIB):** Tax-exclusive F&B pricing with step-by-step `Math.round` integer arithmetic (manual discount, 5% Dine-In Service Charge, 10% PB1 Tax) and strict `Asia/Jakarta` (UTC+7) shift/report cutoffs to prevent rounding drift and midnight rollover bugs.
- **Concurrency-Safe Money Flows:** Checkout, void, webhook, shift and stock writes take a per-branch row lock first, so parallel requests settle a bill once and every `stock_before` continues from the previous `stock_after` (`CheckoutIntegrityTest`).
- **Shift Reconciliation & Anti-Fraud Controls:** Enforces an `OPEN` shift before checkout, blocks shift closing with `409 OPEN_BILLS_EXIST` when unpaid table bills remain, computes blind cash variance (`actual_cash - expected_cash`), and requires Supervisor PIN (`1234`) for manual discounts `> 15%` or atomic `PAID -> VOIDED` reversals (`@Transactional` stock restoration + `audit_logs` diff).
- **QRIS Webhook Signature & Idempotency Inspector:** Simulates asynchronous QRIS settlement via `HMAC-SHA256`-signed webhooks (`X-QRIS-Signature`) with UUID `idempotency_key` deduplication (`200 OK (Idempotent Duplicate Ignored)`), preventing double stock deduction and persisting raw request/response payloads for developer inspection.
- **Immutable Stock Mutation Ledger & Opname:** Tracks every inventory change (`INITIAL`, `STOCK_IN`, `SALE`, `VOID_RETURN`, `OPNAME_ADJUSTMENT`) with `stock_before` / `stock_after` snapshots and computes Stock Opname financial variance (`variance * cost_price`).
- **Multi-Branch RBAC, Profit Analytics & Exports:** Enforces server-side `CASHIER` vs. `OWNER` RBAC and branch-scoping (`Cabang BSD`, `Cabang Kemang`, or `Semua Cabang` monitoring mode), displaying `HPP` (COGS), gross margin, and ECharts trends with `.xlsx` (Apache POI) and `.pdf` (OpenPDF) exports.
- **LangGraph Read-Only AI Store Manager Copilot:** Routed exclusively through a Spring Boot gateway with `OWNER` RBAC, `X-AI-Service-Secret`, and dynamic branch-scope resolution. Uses a 4-node LangGraph workflow (`Intent Router -> SQL Generator -> sqlglot AST Guardrail -> Response & Chart Formatter`) against a dedicated read-only PostgreSQL role (`kopinusa_ai_ro`), collapsible SQL execution traces, Human-in-the-Loop (HITL) action cards, deterministic answers when `GEMINI_API_KEY` is unset, and a clearly labelled backup assistant when Gemini fails (quota, credit, timeout).
- **Bilingual (`ID` / `EN`) & Dual-Theme (`Crisp Paper` / `Counter Night`):** 100% `vue-i18n` key parity across Indonesian and English, semantic Light/Dark CSS tokens, `tabular-nums` financial typography, and 1-click demo onboarding.

---

## Try It in 2 Minutes

1. Open the app, choose **Cashier** on the login page (no sign-up), add **Kopi Susu Gula Aren**, pick **Bawa Pulang** (take away) and pay with **QRIS**. The simulated payment goes through the same signed webhook path a provider would use.
2. Go to **Shift & Rekonsiliasi** and close the shift. The cashier must count the drawer before the expected cash is shown, and unpaid bills block the close with a direct link to each one.
3. Log out and choose **Owner**. On the dashboard, open **Investigasi dengan AI** on the night-shift void alert: the copilot answers with a chart and shows the exact read-only SQL it ran.
4. Open **Log Webhook QRIS** to see verified, duplicate and rejected (`401`) callbacks side by side.

Press **Reset Data Demo** at any time to start over.

---

## Demo Accounts

The application seeds **30 days of realistic WIB transaction history** across **Cabang BSD** and **Cabang Kemang**, including an active `OPEN` shift, planted night-shift void anomalies, low-stock items, a shift cash variance, and co-occurrence patterns for Smart Cross-Sell.

Use the **1-Click Quick-Login** buttons on `/login` or sign in manually:

| Role | Username | Password | Scope |
| :--- | :--- | :--- | :--- |
| **Cashier** | `cashier_bsd` | `kopinusa123` | Cabang BSD (POS, Table Map, Shifts, Transactions) |
| **Owner / Manager** | `owner` | `kopinusa123` | All Branches + Back-Office, Profit Dashboard, Audit, Webhooks & AI Copilot |

- **Demo Supervisor PIN:** `1234` (required for `PAID -> VOIDED` and manual discounts `> 15%`).
- **Reset Demo Data:** Click **Reset Data Demo** in the top header (or call `POST /api/v1/demo/reset` as `OWNER`) to restore the clean 30-day dataset at any time.

---

## Quick Start & Production Stack

### Option 1: Docker Compose (Full Local Stack)

1. **Copy the environment template:**
   ```bash
   cp .env.example .env
   ```
   *(Works without any API key: the copilot then answers from built-in queries. Set `GEMINI_API_KEY` to enable live Gemini SQL generation.)*

2. **Start PostgreSQL 19, Spring Boot Backend, Python AI Service, and Nginx Frontend:**
   ```bash
   docker compose up --build -d
   ```

3. **Open the application:**
   - **Web App (Nginx):** [http://localhost:3000](http://localhost:3000)
   - **Backend API & Swagger UI:** [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html)

*(For frontend HMR during development, run `cd frontend && npm install && npm run dev` and open [http://localhost:5173](http://localhost:5173).)*

### Option 2: Production Container Stack (`docker-compose.prod.yml`)

`docker-compose.prod.yml` runs pre-built GHCR images (`postgres:19-alpine`, `backend`, `ai-service`, `frontend` Nginx bound to `127.0.0.1:3030`) with named volumes for PostgreSQL data (`kopinusa_prod_pgdata`) and menu photo uploads (`kopinusa_prod_uploads`).

1. Copy `.env.prod.example` to `.env.prod` and populate strong secrets (`DB_PASSWORD`, `JWT_SECRET`, `QRIS_WEBHOOK_SECRET`, `AI_SERVICE_SECRET`, `GEMINI_API_KEY`).
2. Start the production stack:
   ```bash
   docker compose -f docker-compose.prod.yml --env-file .env.prod up -d
   ```

---

## Documentation & API Reference

- **[Product Requirements Document (PRD)](docs/prd_kopinusa_pos.md)** — Functional requirements, RBAC matrix, tax/rounding math, shift/void anti-fraud, and AI guardrails.
- **[System Architecture & Mermaid Diagrams](docs/prd_diagrams.md)** — System topology, POS & QRIS webhook sequence, shift/order state machine, and LangGraph SQL pipeline.
- **[System Specification](docs/f-b-pos-system-specification.md)** — Detailed domain specification and non-goals.
- **[OpenAPI 3.x Specification](docs/openapi.json)** — Exported SpringDoc REST API contract (interactive Swagger UI available at `/swagger-ui.html`).

---

## Testing & Verification

Following the project's **Anti-Overtest Policy**, automated tests focus on critical financial invariants, idempotency, RBAC, and AI SQL guardrails:

```bash
# Backend unit & invariant tests (Java / Maven)
cd backend
./mvnw test

# Frontend type-check, lint, i18n key parity, and production build
cd frontend
npm run type-check
npm run lint
npm run i18n:check
npm run build

# AI Service lint, static type-check, and sqlglot/LangGraph guardrail tests
cd ai-service
uv run ruff check app tests
uv run mypy app tests
uv run pytest -v

# Validate production Docker Compose configuration
docker compose -f docker-compose.prod.yml --env-file .env.prod.example config -q

# Browser tests, one worker, against a running local stack (they reset the demo data)
cd frontend
PLAYWRIGHT_BASE_URL=http://localhost:3000 PLAYWRIGHT_API_BASE=http://localhost:8080/api/v1 npm run test:e2e
```

---

## Author & License

Designed and built by **Muhammad Ridho** — [GitHub](https://github.com/edo6661) · [LinkedIn](https://www.linkedin.com/in/muhammad-ridho-81890720a/)

**Copyright (c) 2026 Muhammad Ridho. All rights reserved.**

Published as a portfolio showcase for technical review. The source is proprietary — please do not reuse or redistribute it without permission. If you are interested in licensing, a custom deployment, or related work, feel free to reach out via [LinkedIn](https://www.linkedin.com/in/muhammad-ridho-81890720a/) or [GitHub](https://github.com/edo6661).

See [`LICENSE`](LICENSE) for full terms and [`SECURITY.md`](SECURITY.md) for vulnerability reporting.
