# Product Requirements Document (PRD) — KopiNusa F&B POS & AI Back-Office

> **Product:** KopiNusa — Multi-Branch F&B Point of Sale & AI Store Manager Copilot  
> **Version:** 1.0 (Production Release)  
> **Currency & Timezone:** Indonesian Rupiah (`IDR` / `Rp`, whole-integer rounding) · `Asia/Jakarta` (WIB, UTC+7)

---

## 1. Executive Summary

**KopiNusa** is a full-stack, multi-branch Food & Beverage Point of Sale (POS) and Back-Office Operations platform engineered for cafes and casual dining businesses. It pairs a high-speed cashier counter (Dine-In visual table map, modifiers, smart SQL cross-sell, Cash & simulated QRIS checkout, and thermal receipts) with strict financial integrity (step-by-step integer `Math.round` PB1 & Service Charge math, shift-level blind cash reconciliation, Supervisor PIN-gated voids, immutable stock mutation ledgers, and webhook idempotency logging) and an owner-only **LangGraph AI Store Manager Copilot** backed by read-only `SELECT`-only SQL guardrails.

### Target Personas
- **Cashier:** Operates the POS counter, visual table map (`Dine-In` / `Take Away`), holds/resumes/moves `OPEN_BILL` orders, processes Cash and QRIS payments, and performs shift opening and blind cash reconciliation.
- **Owner / Manager:** Monitors multi-branch revenue, COGS (`HPP`), gross profit & margin (`Cabang BSD`, `Cabang Kemang`, or `Semua Cabang` monitoring mode), manages master menus and tables, executes restocks and stock opnames, audits security-sensitive diffs and QRIS webhooks, exports `.xlsx`/`.pdf` reports, and queries operational insights via the AI Copilot.

---

## 2. Explicit Scope & Non-Goals

To keep counter operations fast and deterministic, the following are intentional **non-goals**:
- No split payments (each order settles via a single payment method: `CASH` or `QRIS`).
- No offline-first / IndexedDB background sync.
- No multi-tenant SaaS isolation (single business entity with multiple branches).
- No multi-layer Bill of Materials (BOM) raw-ingredient deduction (stock deducts directly per menu item).
- No standalone Kitchen Display System (KDS) or customer self-order QR app.
- No partial item returns (use full transaction `VOIDED` with Supervisor PIN instead).

---

## 3. Role-Based Access Control (RBAC) & Branch Guardrails

Server-side RBAC is enforced via stateless JWT authentication (`Spring Security` + `JJWT`) and branch-scoping guards:

| Capability / Module | Cashier | Owner / Manager |
| :--- | :---: | :---: |
| POS Cashier & Visual Table Map | Assigned Branch | Specific Branch Only |
| Shift Management (Open / Close / Blind Reconciliation) | Assigned Branch | Specific Branch Only |
| Transaction History & Void (Supervisor PIN `1234`) | Assigned Branch | Specific or All Branches |
| Global Branch Switcher (`Semua Cabang / ALL`) | — | Yes (Monitoring Only) |
| Profit & Margin Dashboard (HPP) + `.xlsx`/`.pdf` Export | — | Yes |
| Master Data (Menu Items, HPP, Modifiers, Tables) | — | Yes |
| Stock Mutation Ledger, Restock & Stock Opname | — | Yes |
| Immutable Audit Logs (`Before/After` JSON Diff) | — | Yes |
| QRIS Webhook & Idempotency Inspector | — | Yes |
| AI Store Manager Copilot (LangGraph) | — | Yes |

> **Operational Branch Guardrail:** When an Owner switches to `Semua Cabang` (`ALL` monitoring mode), analytical views (Profit Dashboard, Audit Logs, Webhook Logs, AI Copilot) aggregate across all branches, while operational mutation screens (POS, Tables, Shifts, Inventory) prompt the Owner to select a specific branch first.

---

## 4. Core Functional Requirements & Financial Invariants

### 4.1 Whole-Integer Rupiah & Tax Engine
Menu prices are tax-exclusive (standard Indonesian F&B convention). Every percentage calculation uses whole-integer `Math.round` per step to eliminate floating-point drift across receipts, shift cashboxes, and profit reports:
1. `Items Subtotal` = $\sum (\text{base\_price} + \text{modifiers\_price}) \times \text{qty}$
2. `Discount` = $\text{round}(\text{manual\_discount})$ *(manual discount $> 15\%$ requires Supervisor PIN)*
3. `Net Subtotal` = $\text{Items Subtotal} - \text{Discount}$
4. `Service Charge (5%)` = $\text{round}(0.05 \times \text{Net Subtotal})$ for `DINE_IN`; `0` for `TAKE_AWAY`
5. `PB1 Tax (10%)` = $\text{round}(0.10 \times (\text{Net Subtotal} + \text{Service Charge}))$
6. `Grand Total` = $\text{Net Subtotal} + \text{Service Charge} + \text{PB1 Tax}$

### 4.2 POS Order Lifecycle & State Machine
- **Canonical Order Statuses:** `OPEN_BILL` → `PENDING_PAYMENT` → `PAID` → `VOIDED` | `CANCELLED`
- **Visual Table Map (`AVAILABLE` / `OCCUPIED`):** Cashiers can save unpaid `DINE_IN` orders as `OPEN_BILL`, move active `OPEN_BILL` orders between available tables (*Pindah Meja*), or resume them for checkout.
- **Smart Cross-Sell (*Sering Dibeli Bersama*):** Adding items to the cart triggers a fast SQL co-occurrence query over historical `PAID` orders to recommend 1–2 high-affinity pairings with zero LLM latency.
- **Stock Guardrail:** Items with `stock == 0` are flagged `Habis` and disabled. Stock is deducted **atomically only when an order transitions to `PAID`**.

### 4.3 Payment Flows & QRIS Webhook Idempotency
- **Cash Checkout:** Computes `change = amount_tendered - grand_total` on the thermal receipt while crediting **only `grand_total`** to the shift's `expected_cash`.
- **QRIS Simulation & Webhook Guard:**
  1. Checkout creates a `PENDING_PAYMENT` order and payment record with a unique `idempotency_key` (UUID).
  2. Triggering payment simulation sends a signed webhook payload (`HMAC-SHA256` signature verification).
  3. Duplicate deliveries with the same `idempotency_key` return `200 OK (Idempotent Duplicate Ignored)` without double-deducting stock or double-counting revenue.
  4. All webhook requests, signature statuses, and raw JSON payloads are persisted in `webhook_logs` for inspection.

### 4.4 Shift Reconciliation, Void & Anti-Fraud Controls
- **Open Shift Requirement:** Checkouts require an `OPEN` shift in the active branch.
- **Close Shift Blocker:** Attempting to close a shift while `OPEN_BILL` orders remain on tables returns `409 OPEN_BILLS_EXIST` with links to settle or cancel occupied tables first.
- **Blind Cash Reconciliation:**
  $$\text{expected\_cash} = \text{opening\_cash} + \text{total\_paid\_cash\_sales} - \text{total\_voided\_cash\_sales}$$
  $$\text{variance} = \text{actual\_cash} - \text{expected\_cash}$$
  Any non-zero variance is recorded to `audit_logs` (`SHIFT_VARIANCE`).
- **Atomic Void (`PAID` → `VOIDED`):** Requires Supervisor PIN (`1234` in demo) and mandatory reason. Inside a single `@Transactional` boundary, the order becomes `VOIDED`, item quantities are restored via `VOID_RETURN` in `stock_mutations`, `CASH` voids deduct `grand_total` from `expected_cash` (while `QRIS` voids leave `expected_cash` untouched), and an immutable `VOID_TRANSACTION` entry is written to `audit_logs`.

### 4.5 Inventory Ledger, Profit Analytics & Exports
- **Immutable Stock Mutation Ledger (`stock_mutations`):** Every stock change inserts a row (`INITIAL`, `STOCK_IN`, `SALE`, `VOID_RETURN`, `OPNAME_ADJUSTMENT`) with `stock_before`, `stock_after`, `qty_change`, and `reference_id`.
- **Stock Opname:** Compares `system_stock` vs. `physical_stock`, computes unit variance and financial impact (`variance * cost_price`), and logs `OPNAME_ADJUSTMENT` to both `stock_mutations` and `audit_logs`.
- **WIB Profit & Margin Dashboard:** Aggregates daily revenue, `HPP` (COGS), gross profit, and gross margin (`%`) strictly in `Asia/Jakarta` (WIB) across 7/14/30-day presets or custom ranges, with `.xlsx` (Apache POI) and `.pdf` (OpenPDF) report exports.

### 4.6 AI Store Manager Copilot (LangGraph)
- **Gateway Pattern:** The Vue frontend never communicates directly with the Python AI service; all requests route through Spring Boot (`/api/v1/ai/*`) with Owner RBAC, `branch_id` injection, and shared-secret authentication.
- **LangGraph Pipeline:** `Intent Router` → `Read-Only SQL Generator` → `SQL Guardrail & Execution` (up to 2 self-correction retries) → `Response & Chart Formatter`.
- **Security Guardrails:**
  - `sqlglot` AST validation strictly permits single-statement `SELECT` / `WITH ... SELECT` / `UNION` queries and blocks `INSERT`, `UPDATE`, `DELETE`, `DROP`, `ALTER`, or multi-statement payloads.
  - Database connection uses a dedicated read-only PostgreSQL role (`kopinusa_ai_ro`).
  - **Human-in-the-Loop Action Cards:** Operational recommendations (e.g., *Draft Restock +20 pcs*) render confirmation buttons that execute through explicit Spring Boot endpoints and lock (`Applied` / `Sudah Diterapkan`) after execution to prevent duplicate mutations.
  - **Graceful Fallback:** When `AI_FAKE_LLM=true` or when an external LLM key is unavailable/rate-limited, deterministic operational handlers keep all starter prompts, SQL traces, charts, and action cards functional.

---

## 5. Non-Functional & UX Standards

- **Bilingual i18n (`id` & `en`):** 100% key parity across Indonesian and English locales via `vue-i18n`, including backend `error.code` translations and Zod validation messages.
- **Light & Dark Mode:** Selectable `Crisp Paper` (Light) and `Counter Night` (Dark) semantic token themes persisted in `localStorage`.
- **Typography & Ergonomics:** `Plus Jakarta Sans` UI copy paired with `JetBrains Mono` (`tabular-nums`) for all Rupiah amounts, SKUs, and thermal receipts; `>= 44px` counter touch targets.
- **Clean Architecture:**
  - **Backend (`backend/`):** 4-layer Clean Architecture (`delivery/http` → `usecase` → `domain` ← `repository`) with Flyway migrations.
  - **Frontend (`frontend/`):** Feature-sliced modules (`src/features/*`) + reusable UI primitives (`src/components/ui/*`) + TanStack Vue Query.
  - **AI Service (`ai-service/`):** Python 3.14, FastAPI, LangGraph, Pydantic v2, SQLAlchemy 2.0, `sqlglot`.
