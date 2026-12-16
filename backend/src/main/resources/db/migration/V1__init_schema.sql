-- KopiNusa F&B POS & AI Back-Office — Initial PostgreSQL Schema (V1)
-- Matches prepare/DATABASE_SCHEMA.md (whole-integer BIGINT IDR, TIMESTAMPTZ UTC, canonical enums)

CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- 1. branches
CREATE TABLE branches (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code VARCHAR(32) NOT NULL UNIQUE,
    name VARCHAR(120) NOT NULL,
    address TEXT NULL,
    phone VARCHAR(32) NULL,
    timezone VARCHAR(64) NOT NULL DEFAULT 'Asia/Jakarta',
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 2. users
CREATE TABLE users (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    branch_id UUID NULL REFERENCES branches(id),
    username VARCHAR(64) NOT NULL UNIQUE,
    email VARCHAR(120) NOT NULL UNIQUE,
    full_name VARCHAR(120) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(20) NOT NULL CHECK (role IN ('CASHIER', 'OWNER')),
    supervisor_pin_hash VARCHAR(255) NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_users_cashier_branch CHECK (
        (role = 'CASHIER' AND branch_id IS NOT NULL) OR (role = 'OWNER')
    )
);

-- 3. categories
CREATE TABLE categories (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    slug VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(100) NOT NULL,
    sort_order INT NOT NULL DEFAULT 0,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 4. products
CREATE TABLE products (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    category_id UUID NOT NULL REFERENCES categories(id),
    sku VARCHAR(64) NOT NULL UNIQUE,
    slug VARCHAR(120) NOT NULL UNIQUE,
    name VARCHAR(150) NOT NULL,
    description TEXT NULL,
    selling_price BIGINT NOT NULL CHECK (selling_price >= 0),
    cost_price BIGINT NOT NULL CHECK (cost_price >= 0),
    low_stock_threshold INT NOT NULL DEFAULT 5 CHECK (low_stock_threshold >= 0),
    image_path VARCHAR(255) NULL,
    promo_discount_percent INT NOT NULL DEFAULT 0 CHECK (promo_discount_percent BETWEEN 0 AND 100),
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 5. modifier_groups
CREATE TABLE modifier_groups (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    product_id UUID NOT NULL REFERENCES products(id) ON DELETE CASCADE,
    name VARCHAR(100) NOT NULL,
    selection_type VARCHAR(16) NOT NULL CHECK (selection_type IN ('SINGLE', 'MULTIPLE')),
    is_required BOOLEAN NOT NULL DEFAULT FALSE,
    sort_order INT NOT NULL DEFAULT 0
);

-- 6. product_modifiers
CREATE TABLE product_modifiers (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    modifier_group_id UUID NOT NULL REFERENCES modifier_groups(id) ON DELETE CASCADE,
    name VARCHAR(100) NOT NULL,
    price_delta BIGINT NOT NULL DEFAULT 0,
    is_default BOOLEAN NOT NULL DEFAULT FALSE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    sort_order INT NOT NULL DEFAULT 0
);

-- 7. branch_stocks
CREATE TABLE branch_stocks (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    branch_id UUID NOT NULL REFERENCES branches(id),
    product_id UUID NOT NULL REFERENCES products(id),
    stock_qty INT NOT NULL DEFAULT 0 CHECK (stock_qty >= 0),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_branch_stocks_branch_product UNIQUE (branch_id, product_id)
);

-- 8. dining_tables (active_order_id FK added after orders table creation)
CREATE TABLE dining_tables (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    branch_id UUID NOT NULL REFERENCES branches(id),
    code VARCHAR(32) NOT NULL,
    name VARCHAR(64) NOT NULL,
    capacity INT NOT NULL DEFAULT 4 CHECK (capacity > 0),
    status VARCHAR(16) NOT NULL DEFAULT 'AVAILABLE' CHECK (status IN ('AVAILABLE', 'OCCUPIED')),
    active_order_id UUID NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_dining_tables_branch_code UNIQUE (branch_id, code)
);

-- 9. shifts
CREATE TABLE shifts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    branch_id UUID NOT NULL REFERENCES branches(id),
    cashier_id UUID NOT NULL REFERENCES users(id),
    status VARCHAR(16) NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN', 'CLOSED')),
    opening_cash BIGINT NOT NULL CHECK (opening_cash >= 0),
    expected_cash BIGINT NOT NULL DEFAULT 0,
    actual_cash BIGINT NULL,
    variance BIGINT NULL,
    notes TEXT NULL,
    opened_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    closed_at TIMESTAMPTZ NULL
);

CREATE UNIQUE INDEX uq_shifts_one_open_per_branch
    ON shifts (branch_id)
    WHERE status = 'OPEN';

-- 10. orders
CREATE TABLE orders (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    branch_id UUID NOT NULL REFERENCES branches(id),
    shift_id UUID NOT NULL REFERENCES shifts(id),
    cashier_id UUID NOT NULL REFERENCES users(id),
    table_id UUID NULL REFERENCES dining_tables(id),
    order_number VARCHAR(40) NOT NULL UNIQUE,
    order_type VARCHAR(16) NOT NULL CHECK (order_type IN ('DINE_IN', 'TAKE_AWAY')),
    status VARCHAR(24) NOT NULL CHECK (status IN ('OPEN_BILL', 'PENDING_PAYMENT', 'PAID', 'VOIDED', 'CANCELLED')),
    payment_method VARCHAR(16) NULL CHECK (payment_method IN ('CASH', 'QRIS')),
    subtotal BIGINT NOT NULL DEFAULT 0 CHECK (subtotal >= 0),
    discount_percent INT NOT NULL DEFAULT 0 CHECK (discount_percent BETWEEN 0 AND 100),
    discount_amount BIGINT NOT NULL DEFAULT 0 CHECK (discount_amount >= 0),
    net_subtotal BIGINT NOT NULL DEFAULT 0 CHECK (net_subtotal >= 0),
    service_charge BIGINT NOT NULL DEFAULT 0 CHECK (service_charge >= 0),
    tax_amount BIGINT NOT NULL DEFAULT 0 CHECK (tax_amount >= 0),
    grand_total BIGINT NOT NULL DEFAULT 0 CHECK (grand_total >= 0),
    amount_tendered BIGINT NULL CHECK (amount_tendered >= 0),
    change_amount BIGINT NULL CHECK (change_amount >= 0),
    discount_approved_by UUID NULL REFERENCES users(id),
    void_reason TEXT NULL,
    voided_by UUID NULL REFERENCES users(id),
    void_approved_by UUID NULL REFERENCES users(id),
    approved_by_pin BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    paid_at TIMESTAMPTZ NULL,
    voided_at TIMESTAMPTZ NULL,
    cancelled_at TIMESTAMPTZ NULL
);

ALTER TABLE dining_tables
    ADD CONSTRAINT fk_dining_tables_active_order
    FOREIGN KEY (active_order_id) REFERENCES orders(id) ON DELETE SET NULL;

-- 11. order_items
CREATE TABLE order_items (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id UUID NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
    product_id UUID NOT NULL REFERENCES products(id),
    product_name_snapshot VARCHAR(150) NOT NULL,
    qty INT NOT NULL CHECK (qty > 0),
    unit_selling_price BIGINT NOT NULL CHECK (unit_selling_price >= 0),
    unit_cost_price BIGINT NOT NULL CHECK (unit_cost_price >= 0),
    modifiers_total BIGINT NOT NULL DEFAULT 0,
    line_total BIGINT NOT NULL CHECK (line_total >= 0),
    notes VARCHAR(255) NULL
);

-- 12. order_item_modifiers
CREATE TABLE order_item_modifiers (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    order_item_id UUID NOT NULL REFERENCES order_items(id) ON DELETE CASCADE,
    modifier_id UUID NULL REFERENCES product_modifiers(id) ON DELETE SET NULL,
    group_name_snapshot VARCHAR(100) NOT NULL,
    modifier_name_snapshot VARCHAR(100) NOT NULL,
    price_delta_snapshot BIGINT NOT NULL DEFAULT 0
);

-- 13. webhook_logs
CREATE TABLE webhook_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id UUID NOT NULL REFERENCES orders(id),
    branch_id UUID NOT NULL REFERENCES branches(id),
    idempotency_key UUID NOT NULL UNIQUE,
    event_type VARCHAR(64) NOT NULL,
    signature_status VARCHAR(24) NOT NULL CHECK (signature_status IN ('VERIFIED', 'INVALID', 'MISSING')),
    http_status INT NOT NULL,
    is_duplicate BOOLEAN NOT NULL DEFAULT FALSE,
    request_payload JSONB NOT NULL,
    response_payload JSONB NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 14. stock_mutations
CREATE TABLE stock_mutations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    branch_id UUID NOT NULL REFERENCES branches(id),
    product_id UUID NOT NULL REFERENCES products(id),
    actor_user_id UUID NULL REFERENCES users(id),
    type VARCHAR(24) NOT NULL CHECK (type IN ('INITIAL', 'STOCK_IN', 'SALE', 'VOID_RETURN', 'OPNAME_ADJUSTMENT')),
    qty_change INT NOT NULL,
    stock_before INT NOT NULL CHECK (stock_before >= 0),
    stock_after INT NOT NULL CHECK (stock_after >= 0),
    unit_cost_price BIGINT NOT NULL DEFAULT 0 CHECK (unit_cost_price >= 0),
    reference_id VARCHAR(64) NOT NULL,
    notes TEXT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 15. audit_logs
CREATE TABLE audit_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    branch_id UUID NULL REFERENCES branches(id),
    event_type VARCHAR(40) NOT NULL CHECK (event_type IN ('VOID_TRANSACTION', 'LARGE_DISCOUNT', 'SHIFT_VARIANCE', 'STOCK_OPNAME', 'DEMO_RESET', 'PROMO_APPLIED')),
    actor_user_id UUID NOT NULL REFERENCES users(id),
    approver_user_id UUID NULL REFERENCES users(id),
    reference_id VARCHAR(64) NOT NULL,
    reason TEXT NULL,
    before_state JSONB NULL,
    after_state JSONB NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Performance indexes (DATABASE_SCHEMA.md Section 4)
CREATE INDEX idx_orders_branch_status_created ON orders (branch_id, status, created_at DESC);
CREATE INDEX idx_orders_paid_wib ON orders (branch_id, paid_at DESC) WHERE status = 'PAID';
CREATE INDEX idx_orders_shift_status ON orders (shift_id, status);
CREATE INDEX idx_order_items_order_id ON order_items (order_id);
CREATE INDEX idx_order_items_product_id ON order_items (product_id);
CREATE INDEX idx_dining_tables_branch_status ON dining_tables (branch_id, status);
CREATE INDEX idx_stock_mutations_branch_product_created ON stock_mutations (branch_id, product_id, created_at DESC);
CREATE INDEX idx_audit_logs_branch_event_created ON audit_logs (branch_id, event_type, created_at DESC);
CREATE INDEX idx_webhook_logs_order_created ON webhook_logs (order_id, created_at DESC);
