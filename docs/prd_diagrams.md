# KopiNusa — System Architecture & Workflow Diagrams

This document contains Mermaid diagrams illustrating the runtime architecture, POS order & QRIS webhook idempotency sequence, shift/void state & ledger flow, and the LangGraph read-only AI Copilot pipeline.

---

## 1. System Architecture Overview

```mermaid
flowchart LR
    subgraph Client["Web Browser (Vue 3.5 + TypeScript)"]
        UI["POS Counter, Table Map & Owner Back-Office<br/>(Pinia + TanStack Query + ECharts + vue-i18n)"]
    end

    subgraph Edge["Nginx Reverse Proxy (:3030 / :80)"]
        NGX["Static SPA + /api/* Reverse Proxy"]
    end

    subgraph Core["Spring Boot 4.2 API (:8080)"]
        SEC["Spring Security + JJWT + RBAC + BranchGuard"]
        UC["Transactional UseCases<br/>(POS, Shift, Void, Inventory, Analytics, AI Gateway)"]
        DOM["Pure Domain Calculators & Interfaces"]
        REPO["JPA Repositories & Flyway Migrations"]
    end

    subgraph AI["Python AI Service (:8001)"]
        FAPI["FastAPI + Shared Secret Guard"]
        LG["LangGraph Pipeline<br/>(Router -> SQL Gen -> Guardrail -> Formatter)"]
        GLOT["sqlglot AST Validator (SELECT-only)"]
    end

    subgraph DB["PostgreSQL 19 (Asia/Jakarta WIB)"]
        PG["Operational & Ledger Tables"]
        PGRO["Read-Only Role (kopinusa_ai_ro)"]
    end

    LLM["Google Gemini API<br/>(with Deterministic Fallback)"]

    UI -->|HTTPS / JSON| NGX
    NGX -->|"/api/v1/*"| SEC
    SEC --> UC --> DOM
    UC --> REPO --> PG
    UC -->|"/copilot/chat (X-AI-Secret + branch_id)"| FAPI
    FAPI --> LG --> GLOT
    LG <-->|Read-Only SQL| PGRO
    PGRO -.-> PG
    LG <-->|Structured Prompts| LLM
```

---

## 2. POS Order Lifecycle & QRIS Webhook Idempotency

```mermaid
sequenceDiagram
    actor Cashier
    participant POS as Vue POS UI
    participant API as Spring Boot API
    participant DB as PostgreSQL
    participant GW as Simulated QRIS Gateway

    Cashier->>POS: Add items + modifiers, select Dine-In / Take Away
    POS->>API: POST /api/v1/orders (status: PENDING_PAYMENT or OPEN_BILL)
    API->>DB: Save order & items (stock NOT deducted yet)
    API-->>POS: Order created + idempotencyKey (UUID)

    Cashier->>POS: Click "Simulate Payment Success"
    POS->>GW: Trigger simulated QRIS settlement
    GW->>API: POST /api/v1/webhooks/qris (X-Signature + idempotencyKey)
    API->>API: Verify HMAC-SHA256 signature

    alt First delivery (new idempotencyKey)
        API->>DB: BEGIN @Transactional
        API->>DB: Transition order PENDING_PAYMENT -> PAID
        API->>DB: Deduct branch stock & insert SALE in stock_mutations
        API->>DB: Insert webhook_logs (200 OK, VERIFIED)
        API->>DB: COMMIT
        API-->>GW: 200 OK (Processed)
    else Duplicate delivery (existing idempotencyKey)
        API->>DB: Insert webhook_logs (200 OK Idempotent Duplicate Ignored)
        API-->>GW: 200 OK (Duplicate Ignored — zero double deduction)
    end

    POS->>API: Poll / fetch updated order
    API-->>POS: Order PAID -> Render 58mm/80mm Thermal Receipt
```

---

## 3. Shift Reconciliation, Void & Stock Ledger Flow

```mermaid
stateDiagram-v2
    [*] --> OPEN_BILL: Hold Bill on Table (OCCUPIED)
    OPEN_BILL --> CANCELLED: Cancel Open Bill (Table -> AVAILABLE)
    OPEN_BILL --> PENDING_PAYMENT: Resume & Initiate QRIS
    [*] --> PENDING_PAYMENT: Direct QRIS Checkout
    PENDING_PAYMENT --> CANCELLED: Cancel / Change Method
    PENDING_PAYMENT --> PAID: Webhook Verified (Stock Deducted: SALE)
    [*] --> PAID: Direct Cash Checkout (Stock Deducted: SALE)

    PAID --> VOIDED: Supervisor PIN (1234) + Void Reason\n(@Transactional: VOID_RETURN + audit_logs)

    note right of PAID
        Cash SALE credits grand_total
        to shift expected_cash.
    end note

    note right of VOIDED
        Cash VOID deducts grand_total from expected_cash.
        QRIS VOID does NOT alter expected_cash.
    end note
```

---

## 4. LangGraph AI Store Manager Copilot Pipeline

```mermaid
flowchart TD
    Q["Owner Question + Active Branch Context"] --> GW["Spring Boot AI Gateway<br/>(Verify OWNER Role + Inject branch_id)"]
    GW --> R["Node 1: Intent Router<br/>(Analytics / Anomaly / Stock / Out-of-Scope)"]

    R -->|Out of Scope| OOS["Polite Store-Operations Redirect"]
    R -->|In Scope| GEN["Node 2: Read-Only SQL Generator<br/>(Gemini / Deterministic Fallback)"]

    GEN --> VAL["Node 3: sqlglot AST Guardrail<br/>(Allow single SELECT / WITH / UNION only)"]
    VAL -->|Unsafe / Syntax Error| RETRY{"Retries < 2?"}
    RETRY -->|Yes| GEN
    RETRY -->|No| FB["Graceful Fallback Message"]

    VAL -->|Valid Read-Only SQL| EXEC["Execute via kopinusa_ai_ro<br/>(PostgreSQL Read-Only Role)"]
    EXEC -->|DB Error| RETRY
    EXEC -->|Rows Returned| FMT["Node 4: Response & Chart Formatter<br/>(Summary + ECharts JSON + SQL Trace + HITL Action Cards)"]

    FMT --> UI["Render in Chat Bubble<br/>(Action Cards mutate ONLY via explicit Spring Boot API click)"]
```
