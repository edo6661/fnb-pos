import pytest

from app.sql_guardrail import SqlGuardrailError, validate_and_scope_sql


@pytest.mark.parametrize(
    "bad_sql",
    [
        "INSERT INTO orders (id) VALUES ('123')",
        "UPDATE products SET selling_price = 0",
        "DELETE FROM orders WHERE status = 'PAID'",
        "DROP TABLE orders",
        "ALTER TABLE orders ADD COLUMN foo TEXT",
        "TRUNCATE TABLE audit_logs",
        "SELECT * FROM orders; DROP TABLE users;",
        "SELECT password_hash FROM users",
        "SELECT supervisor_pin_hash FROM users",
        "",
    ],
)
def test_blocks_mutating_or_sensitive_sql(bad_sql: str) -> None:
    with pytest.raises(SqlGuardrailError):
        validate_and_scope_sql(bad_sql, branch_id="ALL")


def test_allows_valid_select_and_adds_default_limit() -> None:
    sql = "SELECT id, name FROM branches WHERE is_active = TRUE"
    validated = validate_and_scope_sql(sql, branch_id="ALL")
    assert validated.upper().startswith("SELECT")
    assert "LIMIT 100" in validated.upper()


def test_injects_branch_id_filter_when_branch_scoped() -> None:
    branch_uuid = "11111111-1111-1111-1111-111111111111"
    sql = "SELECT o.id, o.grand_total FROM orders o WHERE o.status = 'PAID'"
    validated = validate_and_scope_sql(sql, branch_id=branch_uuid)
    assert branch_uuid in validated
    assert "branch_id" in validated.lower()


def test_rejects_invalid_branch_uuid() -> None:
    with pytest.raises(SqlGuardrailError):
        validate_and_scope_sql("SELECT * FROM orders", branch_id="not-a-uuid")


def test_allows_cte_union_and_fenced_select() -> None:
    cte_sql = """```sql
    WITH recent_orders AS (
        SELECT id, grand_total FROM orders WHERE status = 'PAID'
    )
    SELECT * FROM recent_orders
    ```"""
    validated_cte = validate_and_scope_sql(cte_sql, branch_id="ALL")
    assert "WITH recent_orders" in validated_cte
    assert "LIMIT 100" in validated_cte.upper()

    union_sql = "SELECT id FROM branches UNION ALL SELECT id FROM categories"
    validated_union = validate_and_scope_sql(union_sql, branch_id="ALL")
    assert "UNION ALL" in validated_union.upper()


def test_allows_multi_cte_revenue_and_hpp_with_branch_scoping() -> None:
    branch_uuid = "22222222-2222-2222-2222-222222222222"
    multi_cte_sql = """
    WITH paid_orders AS (
        SELECT o.id, o.branch_id, o.grand_total
        FROM orders o
        WHERE o.status = 'PAID'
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
    """
    validated = validate_and_scope_sql(multi_cte_sql, branch_id=branch_uuid)
    assert "WITH paid_orders" in validated
    assert "order_hpp" in validated
    assert f"FROM orders WHERE branch_id = '{branch_uuid}'" in validated
    assert "LIMIT 100" in validated.upper()


BRANCH = "33333333-3333-3333-3333-333333333333"


def test_scopes_every_union_half_even_when_one_is_already_filtered() -> None:
    sql = (
        f"SELECT order_number AS ref FROM orders WHERE branch_id = '{BRANCH}' "
        "UNION ALL SELECT reference_id FROM audit_logs"
    )
    validated = validate_and_scope_sql(sql, branch_id=BRANCH)
    assert f"FROM audit_logs WHERE branch_id = '{BRANCH}'" in validated


def test_scoping_keeps_left_join_and_covers_order_items() -> None:
    sql = (
        "SELECT p.name, SUM(oi.qty) FROM products p "
        "LEFT JOIN order_items oi ON oi.product_id = p.id "
        "LEFT JOIN orders o ON o.id = oi.order_id GROUP BY p.name"
    )
    validated = validate_and_scope_sql(sql, branch_id=BRANCH)
    outer_query = validated.rsplit("AS o ON", 1)[1]
    assert "WHERE" not in outer_query
    assert validated.count(BRANCH) == 2


def test_rejects_cte_that_shadows_a_branch_table() -> None:
    sql = "WITH orders AS (SELECT * FROM orders) SELECT * FROM orders"
    with pytest.raises(SqlGuardrailError):
        validate_and_scope_sql(sql, branch_id=BRANCH)
