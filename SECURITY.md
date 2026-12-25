# Security Policy

## Reporting a Vulnerability

If you discover a security vulnerability in **KopiNusa POS**, please report it responsibly rather than opening a public GitHub issue.

- **Contact:** Email **Muhammad Ridho** via the contact details listed on [LinkedIn](https://www.linkedin.com/in/muhammad-ridho-81890720a/) or [GitHub](https://github.com/edo6661), or use GitHub's **Private Vulnerability Reporting** (Security → Advisories → Report a vulnerability) once enabled.
- **What to include:**
  - Description of the vulnerability and potential impact (e.g., RBAC or branch-scoping bypass, Supervisor PIN bypass, QRIS webhook signature/idempotency bypass, XSS, or AI SQL guardrail bypass).
  - Steps to reproduce or a minimal proof-of-concept.
  - Affected endpoint, component, or commit SHA.

## Scope & Demo Environment Notes

- The live demo at `https://pos.edawg.my.id/` runs with intentionally public **1-Click Quick-Login** demo accounts (`cashier_bsd` and `owner`, password `kopinusa123`), demo Supervisor PIN `1234`, and an automated daily `03:00 WIB` dataset reset for portfolio evaluation.
- Please **do not** run automated vulnerability scanners, brute-force attacks, or denial-of-service / LLM token-exhaustion tests against the live demo environment.

## Production Hardening Architecture

- **Secrets & Environment Isolation:** Production credentials (`DB_PASSWORD`, `JWT_SECRET`, `QRIS_WEBHOOK_SECRET`, `AI_SERVICE_SECRET`, `GEMINI_API_KEY`) are supplied via `.env.prod` outside version control and are never baked into container images.
- **AI SQL Guardrails:** The LangGraph AI Copilot runs behind the Spring Boot `OWNER`-only gateway (`X-AI-Service-Secret` + server-injected `branch_id`), validates generated queries with `sqlglot` AST parsing (`SELECT`-only, single statement, blocked system tables/functions), and executes against PostgreSQL using the least-privilege read-only `kopinusa_ai_ro` role.
- **Webhook Integrity:** Simulated QRIS settlement webhooks verify `HMAC-SHA256` signatures (`X-QRIS-Signature`) and enforce UUID `idempotency_key` deduplication inside `@Transactional` boundaries.
