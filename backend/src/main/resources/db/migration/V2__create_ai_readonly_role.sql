-- Idempotent read-only PostgreSQL role for KopiNusa AI Store Manager Copilot.
-- Explicitly excludes users.password_hash and users.supervisor_pin_hash.
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'kopinusa_ai_ro') THEN
        CREATE ROLE kopinusa_ai_ro WITH LOGIN PASSWORD 'kopinusa_ai_ro_dev' NOSUPERUSER NOCREATEDB NOCREATEROLE;
    END IF;
END
$$;

GRANT USAGE ON SCHEMA public TO kopinusa_ai_ro;

GRANT SELECT ON
    branches,
    categories,
    products,
    modifier_groups,
    product_modifiers,
    branch_stocks,
    dining_tables,
    shifts,
    orders,
    order_items,
    order_item_modifiers,
    stock_mutations,
    audit_logs,
    webhook_logs
TO kopinusa_ai_ro;

REVOKE ALL ON users FROM kopinusa_ai_ro;
GRANT SELECT (id, branch_id, username, full_name, role, is_active, created_at, updated_at)
    ON users TO kopinusa_ai_ro;
