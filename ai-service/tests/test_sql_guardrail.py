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
