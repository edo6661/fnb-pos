# KopiNusa — Smart F&B POS & AI Back-Office

A full-stack, multi-branch **Food & Beverage Point of Sale (POS)** and **AI Store Manager Copilot** built for cafes and casual dining operations. **KopiNusa** combines a fast front-of-house cashier counter (visual table map, modifiers, smart SQL cross-sell, Cash & simulated QRIS checkout, 58mm/80mm thermal receipts) with strict financial integrity (whole-integer Rupiah PB1 & Service Charge math, blind shift cash reconciliation, Supervisor PIN-gated voids, immutable stock mutation ledgers, webhook idempotency logging) and an owner-only **LangGraph AI Copilot** backed by read-only `SELECT`-only SQL guardrails.

---

## Key Engineering Highlights

- **Whole-Integer Rupiah & Tax Engine (`Asia/Jakarta` WIB):** Tax-exclusive F&B pricing with step-by-step `Math.round` integer arithmetic (manual discount, 5% Dine-In Service Charge, 10% PB1 Tax) and strict `Asia/Jakarta` (UTC+7) shift/report cutoffs to prevent rounding drift and midnight rollover bugs.
- **Shift Reconciliation & Anti-Fraud Controls:** Enforces an `OPEN` shift before checkout, blocks shift closing with `409 OPEN_BILLS_EXIST` when unpaid table bills remain, computes blind cash variance (`actual_cash - expected_cash`), and requires Supervisor PIN (`1234`) for manual discounts $> 15\%$ or atomic `PAID -> VOIDED` reversals (`@Transactional` stock restoration + `audit_logs` diff).
- **QRIS Webhook Signature & Idempotency Inspector:** Simulates asynchronous QRIS settlement via `HMAC-SHA256`-signed webhooks with UUID `idempotency_key` deduplication (`200 OK (Idempotent Duplicate Ignored)`), preventing double stock deduction and persisting raw request/response payloads for developer inspection.
- **Immutable Stock Mutation Ledger & Opname:** Tracks every inventory change (`INITIAL`, `STOCK_IN`, `SALE`, `VOID_RETURN`, `OPNAME_ADJUSTMENT`) with `stock_before` / `stock_after` snapshots and computes Stock Opname financial variance (`variance * cost_price`).
- **Multi-Branch RBAC, Profit Analytics & Exports:** Enforces server-side `CASHIER` vs. `OWNER` RBAC and branch-scoping (`Cabang BSD`, `Cabang Kemang`, or `Semua Cabang` monitoring mode), displaying `HPP` (COGS), gross margin, and ECharts trends with `.xlsx` (Apache POI) and `.pdf` (OpenPDF) exports.
- **LangGraph Read-Only AI Store Manager Copilot:** Routed exclusively through a Spring Boot gateway with `OWNER` RBAC and `branch_id` injection. Uses a 4-node LangGraph workflow (`Intent Router -> SQL Generator -> sqlglot AST Guardrail -> Response & Chart Formatter`) against a dedicated read-only PostgreSQL role (`kopinusa_ai_ro`), collapsible SQL execution traces, Human-in-the-Loop (HITL) action cards, and deterministic fallback when `GEMINI_API_KEY` is unset.
- **Bilingual (`ID` / `EN`) & Dual-Theme (`Crisp Paper` / `Counter Night`):** 100% `vue-i18n` key parity across Indonesian and English, semantic Light/Dark CSS tokens, `tabular-nums` financial typography, and 1-click demo onboarding.

---

## Screenshots

| Entry Showcase & 1-Click Demo Login | POS Counter & Modifiers |
| :---: | :---: |
| ![Login Showcase](docs/screenshots/01-login-showcase.png) | ![POS Counter](docs/screenshots/02-pos-counter.png) |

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
| **Backend** | Java 25 LTS (toolchain 21+), Spring Boot 4.2, Spring Security (Stateless JWT via JJWT), Spring Data JPA, Flyway, SpringDoc OpenAPI 3.2, Apache POI, OpenPDF, JUnit 5 & Mockito |
| **Frontend** | Node.js 26 LTS, Vue 3.5 (`<script setup lang="ts">`), Vite 8, TypeScript, Pinia 4, Vue Router 5, TanStack Vue Query, Axios, VeeValidate + Zod, `vue-i18n` 11, Tailwind CSS 4, Reka UI / shadcn-vue, `@lucide/vue`, ECharts 6, Vitest & Playwright |
| **Database** | PostgreSQL 19 (`Asia/Jakarta` WIB, Flyway versioned migrations, read-only AI role) |
| **AI Service** | Python 3.14 (`uv`), FastAPI, Pydantic v2, LangGraph, LangChain, Google Gemini (`langchain-google-genai`), SQLAlchemy 2.0, `sqlglot`, Ruff, Mypy, pytest |
| **Infrastructure** | Docker & Docker Compose, Nginx reverse proxy, GitHub Actions CI/CD |

---

## Demo Accounts & Quick Tour

The application seeds **30 days of realistic WIB transaction history** across **Cabang BSD** and **Cabang Kemang**, including an active `OPEN` shift, planted night-shift void anomalies, low-stock items, a shift cash variance, and co-occurrence patterns for Smart Cross-Sell.

Use the **1-Click Quick-Login** buttons on `/login` or sign in manually:

| Role | Username | Password | Scope |
| :--- | :--- | :--- | :--- |
| **Cashier** | `cashier_bsd` | `kopinusa123` | Cabang BSD (POS, Table Map, Shifts, Transactions) |
| **Owner / Manager** | `owner` | `kopinusa123` | All Branches + Back-Office, Profit Dashboard, Audit, Webhooks & AI Copilot |

- **Demo Supervisor PIN:** `1234` (required for `PAID -> VOIDED` and manual discounts $> 15\%$).
- **Reset Demo Data:** Click **Reset Data Demo** in the top header (or call `POST /api/v1/demo/reset` as `OWNER`) to restore the clean 30-day dataset at any time.

---

## Quick Start

### Option 1: Docker Compose (Backend + PostgreSQL + AI Service)

1. Copy the environment template:
   ```bash
   cp .env.example .env
   ```
   *(Optional: set `GEMINI_API_KEY` and `AI_FAKE_LLM=false` in `.env` to enable live Gemini SQL generation; otherwise `AI_FAKE_LLM=true` provides full deterministic fallback.)*

2. Start the backend, PostgreSQL 19, and AI service:
   ```bash
   docker compose up --build -d
   ```

3. Start the frontend dev server:
   ```bash
   cd frontend
   npm install
   npm run dev
   ```
   Open `http://localhost:5173` in your browser.

### Option 2: Production-Style Container Stack (`docker-compose.prod.yml`)

Copy `.env.prod.example` to `.env.prod`, fill in strong hex secrets, and run:
```bash
docker compose -f docker-compose.prod.yml --env-file .env.prod up -d
```

---

## Documentation & API Reference

- **[Product Requirements Document (PRD)](docs/prd_kopinusa_pos.md)** — Functional requirements, RBAC matrix, tax/rounding math, shift/void anti-fraud, and AI guardrails.
- **[System Architecture & Mermaid Diagrams](docs/prd_diagrams.md)** — System topology, POS & QRIS webhook sequence, shift/order state machine, and LangGraph SQL pipeline.
- **[System Specification](docs/f-b-pos-system-specification.md)** — Detailed domain specification and non-goals.
- **[OpenAPI 3.x Specification](docs/openapi.json)** — Exported SpringDoc REST API contract (interactive Swagger UI available at `/swagger-ui.html` when running the backend).
