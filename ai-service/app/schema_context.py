# ruff: noqa: E501
DB_SCHEMA_SUMMARY = """
PostgreSQL 19 Schema for KopiNusa F&B POS (all currency in whole-integer IDR BIGINT, timestamps in TIMESTAMPTZ; use AT TIME ZONE 'Asia/Jakarta' for WIB dates):

1. branches (id UUID PK, code VARCHAR, name VARCHAR, address TEXT, is_active BOOLEAN)
2. users (id UUID PK, branch_id UUID NULL FK->branches.id, username VARCHAR, full_name VARCHAR, role VARCHAR['CASHIER','OWNER'], is_active BOOLEAN)
   -- NEVER query password_hash or supervisor_pin_hash
3. categories (id UUID PK, name VARCHAR, sort_order INT, is_active BOOLEAN)
4. products (id UUID PK, category_id UUID FK->categories.id, sku VARCHAR, slug VARCHAR, name VARCHAR, selling_price BIGINT, cost_price BIGINT, low_stock_threshold INT, promo_discount_percent INT, is_active BOOLEAN)
5. branch_stocks (id UUID PK, branch_id UUID FK->branches.id, product_id UUID FK->products.id, stock_qty INT, updated_at TIMESTAMPTZ)
6. dining_tables (id UUID PK, branch_id UUID FK->branches.id, code VARCHAR, name VARCHAR, capacity INT, status VARCHAR['AVAILABLE','OCCUPIED'], active_order_id UUID)
7. shifts (id UUID PK, branch_id UUID FK->branches.id, cashier_id UUID FK->users.id, status VARCHAR['OPEN','CLOSED'], opening_cash BIGINT, expected_cash BIGINT, actual_cash BIGINT, variance BIGINT, opened_at TIMESTAMPTZ, closed_at TIMESTAMPTZ)
8. orders (id UUID PK, order_number VARCHAR, branch_id UUID FK->branches.id, shift_id UUID FK->shifts.id, cashier_id UUID FK->users.id, table_id UUID, order_type VARCHAR['DINE_IN','TAKE_AWAY'], status VARCHAR['OPEN_BILL','PENDING_PAYMENT','PAID','VOIDED','CANCELLED'], subtotal BIGINT, discount_percent INT, discount_amount BIGINT, net_subtotal BIGINT, service_charge BIGINT, tax_amount BIGINT, grand_total BIGINT, payment_method VARCHAR['CASH','QRIS'], void_reason TEXT, paid_at TIMESTAMPTZ, voided_at TIMESTAMPTZ, created_at TIMESTAMPTZ)
9. order_items (id UUID PK, order_id UUID FK->orders.id, product_id UUID FK->products.id, product_name_snapshot VARCHAR, qty INT, unit_selling_price BIGINT, unit_cost_price BIGINT, modifiers_total BIGINT, line_total BIGINT)
10. stock_mutations (id UUID PK, branch_id UUID FK->branches.id, product_id UUID FK->products.id, actor_user_id UUID, type VARCHAR['INITIAL','STOCK_IN','SALE','VOID_RETURN','OPNAME_ADJUSTMENT'], qty_change INT, stock_before INT, stock_after INT, unit_cost_price BIGINT, reference_id VARCHAR, notes TEXT, created_at TIMESTAMPTZ)
11. audit_logs (id UUID PK, branch_id UUID FK->branches.id, actor_user_id UUID, approver_user_id UUID, event_type VARCHAR['VOID_TRANSACTION','LARGE_DISCOUNT','SHIFT_VARIANCE','STOCK_OPNAME','DEMO_RESET','PROMO_APPLIED'], reference_id VARCHAR, reason TEXT, before_state JSONB, after_state JSONB, created_at TIMESTAMPTZ)

Important rules:
- Revenue (omzet) = SUM(orders.grand_total) WHERE status = 'PAID'
- Net sales = SUM(orders.net_subtotal) WHERE status = 'PAID'
- HPP (COGS) = SUM(order_items.qty * order_items.unit_cost_price) for PAID orders
- Gross Profit (laba kotor) = Revenue - HPP
- CRITICAL JOIN RULE: NEVER join `orders` directly to `order_items` when summing `orders.grand_total` or `orders.net_subtotal` (a direct join multiplies `grand_total` by item count!). Always pre-aggregate `order_items` per `order_id` in a separate CTE first:
  Example multi-CTE pattern for Revenue + HPP + Gross Profit:
  WITH paid_orders AS (
    SELECT o.id, o.branch_id, o.grand_total, o.net_subtotal
    FROM orders o
    WHERE o.status = 'PAID'
      AND (COALESCE(o.paid_at, o.created_at) AT TIME ZONE 'Asia/Jakarta')::date >= (CURRENT_TIMESTAMP AT TIME ZONE 'Asia/Jakarta')::date - INTERVAL '6 days'
  ),
  order_hpp AS (
    SELECT oi.order_id, SUM(oi.qty * oi.unit_cost_price) AS hpp
    FROM order_items oi
    INNER JOIN paid_orders po ON po.id = oi.order_id
    GROUP BY oi.order_id
  )
  SELECT b.name AS branch_name,
         COALESCE(SUM(po.grand_total), 0) AS total_revenue,
         COALESCE(SUM(oh.hpp), 0) AS total_hpp,
         COALESCE(SUM(po.grand_total), 0) - COALESCE(SUM(oh.hpp), 0) AS gross_profit
  FROM paid_orders po
  JOIN branches b ON b.id = po.branch_id
  LEFT JOIN order_hpp oh ON oh.order_id = po.id
  GROUP BY b.id, b.name
- WIB Calendar-Day Window (matches Dashboard):
  - Last 7 days ("seminggu" / "7 hari"): (COALESCE(o.paid_at, o.created_at) AT TIME ZONE 'Asia/Jakarta')::date >= (CURRENT_TIMESTAMP AT TIME ZONE 'Asia/Jakarta')::date - INTERVAL '6 days'
  - Last 30 days ("30 hari" / "sebulan"): (COALESCE(o.paid_at, o.created_at) AT TIME ZONE 'Asia/Jakarta')::date >= (CURRENT_TIMESTAMP AT TIME ZONE 'Asia/Jakarta')::date - INTERVAL '29 days'
  - Today ("hari ini"): (COALESCE(o.paid_at, o.created_at) AT TIME ZONE 'Asia/Jakarta')::date = (CURRENT_TIMESTAMP AT TIME ZONE 'Asia/Jakarta')::date
- SQL Syntax Rules:
  - Every subquery in FROM / JOIN MUST start with SELECT (never write `LEFT JOIN ( oi.order_id ... )`).
  - Every non-aggregated column in SELECT must appear in GROUP BY (never reference ungrouped CTE/subquery columns without SUM/COALESCE(SUM(...), 0)).
- Night shift void anomaly = orders WHERE status = 'VOIDED' AND (EXTRACT(HOUR FROM COALESCE(voided_at, created_at) AT TIME ZONE 'Asia/Jakarta') >= 17 OR EXTRACT(HOUR FROM COALESCE(voided_at, created_at) AT TIME ZONE 'Asia/Jakarta') < 5)
- Always filter by branch_id when a specific branch_id UUID is provided.
"""
