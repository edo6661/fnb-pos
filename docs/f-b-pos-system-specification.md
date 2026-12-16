# System Specification: Smart F&B POS & AI Back-Office

> **Purpose:** Blueprint & functional specification for AI coding agents (Cursor, Antigravity, etc.). This document defines the finalized scope, user flows, business rules, and technical guardrails for a portfolio-grade **F&B Point of Sale (POS)** web application with **LangGraph AI Copilot**.

---

## 1. Product Positioning & Core Principles

* **Domain:** Food & Beverage (Coffee Shop / Cafe / Casual Dining) with multiple branches under one business entity.
* **Demo-First UX:** Every core feature must be testable by a reviewer (HR, business owner, or senior developer) in **a single browser tab within 1–2 minutes**, without external hardware, webcam, or multi-device setup.
* **Explicit Non-Goals (DO NOT BUILD):**
  * No Split Payment (use a single payment method per order: `CASH` or `QRIS`).
  * No Offline-First / IndexedDB background sync.
  * No full Multi-Tenant SaaS architecture (use a single business with 2–3 branches).
  * No multi-layer Bill of Materials (BOM) / raw ingredient recipe deduction (deduct directly from menu item stock).
  * No separate Kitchen Display System (KDS) or QR Self-Order customer app.
  * No webcam barcode scanning or AI Vision receipt OCR.
  * No partial retail item returns (use full transaction Void instead).

---

## 2. Global Standards, Currency, Timezone & State Machines

### 2.1 Currency, Rounding & Timezone Rules

* **Currency:** Indonesian Rupiah (`IDR` / `Rp`) stored and displayed as **whole integers without decimals** (e.g., `Rp 25.000`).
* **Rounding Rule:** All percentage calculations (manual discount, Service Charge 5%, and PB1 Tax 10%) must be rounded to the **nearest whole integer** (`Math.round`) at each step so receipts, profit reports, and shift cash reconciliation never suffer from floating-point discrepancies.
* **Timezone:** All timestamps, daily sales cutoffs, shift opening/closing dates, and 30-day chart aggregations must strictly use **WIB (`Asia/Jakarta`, UTC+7)** so daily reports do not roll over at 07:00 WIB due to UTC defaults.

### 2.2 Explicit State Machines & Enums

Use these exact canonical status names consistently across backend, database, and UI:

* **Order Status:**
  * `OPEN_BILL` (Saved/Hold Bill on a table, unpaid, stock not deducted)
  * `PENDING_PAYMENT` (QRIS generated, awaiting simulated webhook, stock not deducted)
  * `PAID` (Payment confirmed, stock deducted, counted in revenue & shift)
  * `VOIDED` (Previously `PAID` order canceled via Supervisor PIN, stock restored)
  * `CANCELLED` (Canceled while still `OPEN_BILL` or `PENDING_PAYMENT` before payment)
* **Table Status:** `AVAILABLE`, `OCCUPIED`
* **Shift Status:** `OPEN`, `CLOSED`
* **Stock Mutation Types:** `INITIAL`, `STOCK_IN` (Restock), `SALE`, `VOID_RETURN`, `OPNAME_ADJUSTMENT`

---

## 3. Global Navigation, Auth & Demo Experience

### 3.1 1-Click Role Login & RBAC Matrix

Provide instant login buttons on the login screen without requiring manual registration or password typing:

| Feature / Page | Cashier | Owner / Manager |
| :--- | :---: | :---: |
| POS Cashier & Visual Table Map | Yes | Yes |
| Shift Management (Open / Close Shift) | Yes (Own Branch) | Yes (All Branches) |
| Transaction History & Void (Requires PIN) | Yes (Branch) | Yes (All Branches) |
| Branch Switcher (`Semua Cabang` Mode) | No (Assigned Branch) | Yes |
| Profit & Margin Dashboard (HPP) + Export | No | Yes |
| Master Data (Menu, HPP, Modifiers, Tables) | No | Yes |
| Stock Mutation Ledger, Restock & Opname | No | Yes |
| Immutable Audit Log & Webhook Logs | No | Yes |
| AI Store Manager Copilot (LangGraph) | No | Yes |

### 3.2 Multi-Branch Switcher & Guardrails

* Global dropdown in the top header: `Cabang BSD`, `Cabang Kemang`, and `Semua Cabang` (Owner only).
* **Monitoring Mode (`Semua Cabang`):** Allowed on Dashboard Profit, Transaction History, Audit Log, Webhook Logs, and AI Copilot.
* **Operational Guardrail:** If Owner opens operational screens (**POS Cashier**, **Table Map**, **Shift**, **Restock**, or **Stock Opname**) while in `Semua Cabang` mode, prompt them to select a specific branch first.

### 3.3 Demo Reset & Guidance

* Include a subtle **"Reset Data Demo"** button (or scheduled reset mechanism) to restore the database to its clean 30-day pre-seeded state.
* Include a collapsible **"Coba dalam 2 Menit"** (Quick Tour) floating widget highlighting 4 key actions:
  1. Create a Dine-In order & simulate QRIS payment.
  2. Test Void transaction using Supervisor PIN (`1234`).
  3. Trigger AI Copilot from the Dashboard Anomaly Card.
  4. Inspect Webhook & Idempotency Logs.

---

## 4. Finalized Feature Modules & System Flows

### Module 1: POS Cashier & Visual Table Map

* **Visual Table Map (Cashier-Operated):**
  * Grid layout representing cafe tables (`Meja 01` – `Meja 12`) with color-coded statuses:
    * `AVAILABLE` (Green)
    * `OCCUPIED` (Red — linked to an active `OPEN_BILL` order)
  * **Flows:**
    * Cashier selects `Dine-In` (picks a table) or `Take Away`.
    * **Hold Bill (`OPEN_BILL`):** Save an unpaid order to a table so the customer can pay later.
    * **Move Table (Pindah Meja):** Cashier can transfer an active `OPEN_BILL` order from one table to another `AVAILABLE` table.
* **Cart, Variants, Modifiers & Stock Guardrail:**
  * Clicking a menu item opens a quick modal for variants/modifiers (e.g., Size: Regular/Large, Ice Level, Sugar Level, Extra Topping) that dynamically adjusts item pricing.
  * **Out-of-Stock Rule:** Items with `stock == 0` display a `Habis` badge and cannot be added to the cart.
  * **Stock Deduction Timing:** Stock is deducted **only when the order reaches `PAID`**, not when saved as `OPEN_BILL` or `PENDING_PAYMENT`.
* **Smart Cross-Sell ("Sering Dibeli Bersama"):**
  * When an item is added to the cart, display 1–2 instant pairing recommendations below the cart (e.g., *"Sering dibeli bersama: Butter Croissant — \[+ Tambah\]"*).
  * Powered by a fast SQL co-occurrence query over historical transaction data (zero LLM latency).
* **Standard F&B Pricing, Tax (PB1) & Service Charge Formula:**
  * Menu prices are **tax-exclusive** (standard Indonesian cafe/restaurant convention):
    1. `Items Subtotal` = sum of `(base_price + modifiers_price) * qty`
    2. `Discount` = rounded manual discount amount (triggers Supervisor PIN if $> 15\%$)
    3. `Net Subtotal` = `Items Subtotal - Discount`
    4. `Service Charge (5%)` = `round(0.05 * Net Subtotal)` (**Dine-In only**; `0` for Take Away)
    5. `Tax / PB1 (10%)` = `round(0.10 * (Net Subtotal + Service Charge))`
    6. `Grand Total` = `Net Subtotal + Service Charge + Tax`
* **Checkout (Cash & QRIS Simulation) + Thermal Receipt:**
  * **Cash Payment & Change (Kembalian):**
    * Cashier inputs `amount_tendered` (uang diterima, with quick denomination buttons e.g., Pas, 50k, 100k).
    * System calculates `change = amount_tendered - grand_total` and prints both on the receipt.
    * **Shift Ledger Rule:** Only `grand_total` (net bill value) is added to the shift's `expected_cash`, **not** `amount_tendered`.
  * **QRIS Payment Simulation:**
    1. Create a `PENDING_PAYMENT` order/payment record with a unique `idempotency_key`.
    2. Display a dummy QR code modal with a **"Simulasikan Pembayaran Sukses"** button and a **"Batal / Ubah Metode"** button.
    3. Clicking *"Simulasikan Pembayaran Sukses"* fires a simulated payment gateway webhook to the backend (with signature verification & idempotency check), transitioning the order to `PAID` and deducting stock.
  * **Thermal Receipt Preview:** Upon `PAID`, display a clean 58mm/80mm thermal receipt preview (branch info, order number, itemized modifiers, service charge, PB1 10%, payment & change details) with a print/close option.

---

### Module 2: Shift Management, Void & Anti-Fraud Control

* **Cashier Shift Lifecycle:**
  * **Open Shift Requirement:** Cashier cannot complete checkout if no shift is currently `OPEN` for that branch (show a prompt/banner to open a shift first). *Note: The seeder pre-opens an active shift for today so reviewers can test checkout immediately.*
  * **Close Shift Guardrail (Open Bills):** If there are still `OPEN_BILL` / unpaid table orders when clicking *Close Shift*, **block closing** and list the occupied tables that must be settled or canceled first.
  * **Blind Cash Reconciliation:** Cashier counts physical cash and inputs `actual_cash`. System computes:
    * `expected_cash = opening_cash + total_paid_cash_sales - total_voided_cash_sales`
    * `variance = actual_cash - expected_cash`
    * Display clear visual status (Green = Exact, Red = Shortage/Overage) and log any non-zero variance to `audit_logs`.
* **Supervisor PIN Approval (Void & Large Manual Discount):**
  * Sensitive actions—**Voiding a `PAID` transaction** or applying a **manual discount $> 15\%$**—trigger a Supervisor PIN modal with a visible demo hint (`Demo Supervisor PIN: 1234`).
  * **Void Transaction Flow (Atomic DB Transaction):**
    1. Verify Supervisor PIN and require a mandatory `void_reason`.
    2. Restrict Void to transactions within the current active shift (or Owner-only for past closed shifts) so historical shift reports remain consistent.
    3. Update transaction status to `VOIDED`.
    4. Restore item quantities back to branch stock and record a `VOID_RETURN` entry in `stock_mutations`.
    5. **Cash vs. QRIS Impact:** If the voided order was `CASH`, deduct `grand_total` from the active shift's `expected_cash`. If it was `QRIS`, do **not** alter `expected_cash` (only reduce non-cash revenue).
    6. Write an immutable record to `audit_logs`.
* **Immutable Audit Log Page:**
  * Displays chronological security-sensitive events (`VOID_TRANSACTION`, `LARGE_DISCOUNT`, `SHIFT_VARIANCE`, `STOCK_OPNAME`) showing timestamp, actor, approver, branch, reason, and before/after values.

---

### Module 3: Profit Dashboard, Inventory & Master Data

* **Profit & Margin Dashboard (HPP / COGS):**
  * Every product stores both `selling_price` and `cost_price` (HPP).
  * Dashboard displays KPI cards and trend charts for: **Total Revenue (Omzet)**, **Gross Profit (Laba Kotor)**, **Gross Margin (%)**, and **Total Transactions**.
  * Include **Export to Excel (.xlsx) / PDF** button for sales and profit reports.
* **Stock Mutation Ledger (Kartu Mutasi Stok):**
  * Never rely solely on overwriting a `stock` integer. Every stock change must insert an immutable row into `stock_mutations` containing: `product_id`, `branch_id`, `type` (`INITIAL`, `STOCK_IN`, `SALE`, `VOID_RETURN`, `OPNAME_ADJUSTMENT`), `qty_change`, `stock_before`, `stock_after`, `reference_id` (e.g., `#INV-019`), and `created_at`.
  * Display low-stock warning badges on products below their threshold.
* **Manual Restock (`STOCK_IN`) & Stock Opname:**
  * **Restock Form:** Simple form to add incoming stock per branch (also triggered by AI Copilot's 1-Click Restock action), logging `STOCK_IN` into `stock_mutations`.
  * **Stock Opname:** Table listing current `system_stock` per product for the selected branch. Manager inputs `physical_stock`; system calculates unit variance and **financial loss/gain in Rupiah (`variance * cost_price`)**, logging `OPNAME_ADJUSTMENT` into `stock_mutations` and `audit_logs`.
* **Minimal Master Data Management (Owner):**
  * Basic CRUD for **Menu Items** (name, category, `selling_price`, `cost_price`/HPP, variants/modifiers, active status) and **Branch Tables** (`Meja 01`, etc.).

---

### Module 4: AI Store Manager Copilot (LangGraph)

* **Proactive Anomaly Card on Dashboard:**
  * Display a prominent alert card on the main Owner Dashboard derived from seeded/live data (e.g., *"Anomali Terdeteksi: Void pada Shift Malam Cabang BSD naik 3x minggu ini — \[Investigasi dengan AI\]"*).
  * Clicking the button navigates directly to AI Copilot and auto-submits the investigation prompt.
* **Quick Prompt Chips:**
  * Provide 3–4 clickable starter prompts above the chat input so reviewers don't have to type:
    * *"Bandingkan omzet & profit 7 hari terakhir antar cabang"*
    * *"Investigasi anomali void minggu ini"*
    * *"Cek produk stok kritis & sarankan restock"*
    * *"5 menu paling laris dan paling sepi bulan ini"*
* **LangGraph Agentic Workflow:**
  * **Nodes:** `Intent Router` → `Read-Only SQL Generator` → `SQL Guardrail & Execution` (with max 2 self-correction retries on SQL error) → `Response & Chart Formatter`.
* **Security, Scope & Fallback Guardrails:**
  * **Strict Read-Only SQL:** Only allow `SELECT` statements; strictly block `INSERT`, `UPDATE`, `DELETE`, `DROP`, `ALTER`, or multi-statement queries. Inject `branch_id` filter automatically when a specific branch is selected.
  * **Mutation Boundary:** The AI agent must never mutate database records directly via SQL—all state-changing actions must go through explicit **Human-in-the-Loop** confirmation buttons.
  * **Out-of-Scope Handling:** If a user asks unrelated questions outside store operations/data, politely decline and redirect them to available store analytics.
  * **Graceful Error & Rate-Limit Fallback:** If SQL generation fails after max retries or the LLM API hits a rate limit/timeout, display a clean, user-friendly fallback message in the chat bubble without crashing the UI.
* **Rich Visual Output in Chat:**
  1. **Interactive Chart:** Return structured JSON alongside text so the frontend renders Bar/Line charts directly inside the chat bubble.
  2. **Collapsible Agent Trace ("Lihat Proses Agent"):** A dropdown above the AI answer showing the LangGraph execution steps (`Router → Generate SQL → Validasi → Render Chart`) and the exact SQL query executed.
  3. **1-Click Actionable Cards (Human-in-the-Loop):** For operational recommendations (e.g., low stock or slow-moving items), render an action card with a confirmation button (e.g., **"Buat Draft Restock (+20 pcs)"** or **"Aktifkan Promo Diskon 15%"**). Once clicked and executed, **disable the button (`Sudah Diterapkan`)** to prevent duplicate mutations.

---

### Module 5: Webhook & Idempotency Log Inspector

* A dedicated technical tab/drawer (`Webhook Logs`) aimed at senior developers.
* Logs every simulated QRIS webhook event with:
  * Timestamp & Event Type (`payment.succeeded`)
  * `idempotency_key` (UUID)
  * Signature Verification Status (`VERIFIED`)
  * HTTP Status (`200 OK` or `200 OK (Idempotent Duplicate Ignored)`)
  * Expandable raw JSON Request/Response payload.

---

## 5. Pre-Seeded Data Strategy (30 Days)

To ensure charts, cross-sell, and AI Copilot feel immediately alive upon first visit, the database seeder must generate **30 days of realistic F&B transaction history** across 2 branches (`Cabang BSD` and `Cabang Kemang`) with **intentional planted scenarios**:

1. **Active Open Shift Today:** Pre-seed an `OPEN` shift at `Cabang BSD` so reviewers can immediately test POS checkout and then test Close Shift.
2. **Planted Fraud/Void Anomaly:** One night-shift cashier at `Cabang BSD` has 6–7 `VOIDED` cash transactions in the last 7 days (triggers the Dashboard Anomaly Card & AI investigation).
3. **Planted Low-Stock Items:** 2–3 top-selling menu items have remaining stock $\le 3$ units (triggers Low-Stock Alerts & AI Restock Action Card).
4. **Planted Shift Variance:** Yesterday's closed shift has a cash shortage of `-Rp 50.000` visible in Shift History & Audit Logs.
5. **Planted Co-Occurrence Pattern:** High frequency of `Kopi Susu Gula Aren` + `Butter Croissant` bought together so the Smart Cross-Sell feature reliably suggests relevant pairings.