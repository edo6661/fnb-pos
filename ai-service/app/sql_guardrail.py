import re
from datetime import date, datetime
from decimal import Decimal
from typing import Any
from uuid import UUID

import sqlglot
from sqlalchemy import create_engine, text
from sqlalchemy.engine import Engine
from sqlglot import exp

from app.config import get_settings

BRANCH_SCOPED_TABLES = {
    "orders",
    "shifts",
    "branch_stocks",
    "dining_tables",
    "stock_mutations",
    "audit_logs",
    "webhook_logs",
}

FORBIDDEN_COLUMNS = {
    "password_hash",
    "supervisor_pin_hash",
}

FORBIDDEN_TABLES = {
    "pg_shadow",
    "pg_authid",
    "pg_roles",
    "pg_user",
}

FORBIDDEN_AST_TYPES = (
    exp.Insert,
    exp.Update,
    exp.Delete,
    exp.Drop,
    exp.Alter,
    exp.Create,
    exp.Command,
    exp.Commit,
    exp.Rollback,
    exp.Grant,
    exp.Merge,
    exp.Set,
    exp.Use,
)


class SqlGuardrailError(ValueError):
    """Raised when generated SQL violates read-only or scoping rules."""


def _is_valid_uuid(value: str) -> bool:
    try:
        UUID(value)
        return True
    except ValueError:
        return False


def _branch_rows(table_name: str, branch_id: str) -> exp.Select:
    if table_name == "order_items":
        # order lines carry no branch_id, so they are scoped through their order
        branch_orders = (
            exp.select("id").from_("orders").where(exp.column("branch_id").eq(branch_id))
        )
        return (
            exp.select("*")
            .from_("order_items")
            .where(exp.column("order_id").isin(query=branch_orders))
        )
    return exp.select("*").from_(table_name).where(exp.column("branch_id").eq(branch_id))


def _scope_tables_to_branch(ast: exp.Expression, branch_id: str) -> None:
    """Swap every branch-owned table for its rows of one branch.

    Filtering at the table, not in one WHERE, also covers each UNION half and keeps LEFT JOINs.
    """
    scoped = BRANCH_SCOPED_TABLES | {"order_items"}
    shadowed = scoped & {cte.alias_or_name.lower() for cte in ast.find_all(exp.CTE)}
    if shadowed:
        raise SqlGuardrailError(f"CTE must not reuse a table name: {', '.join(sorted(shadowed))}")

    for table in list(ast.find_all(exp.Table)):
        name = table.name.lower()
        if name in scoped:
            table.replace(_branch_rows(name, branch_id).subquery(table.alias_or_name))


def validate_and_scope_sql(raw_sql: str, branch_id: str | None = None) -> str:
    """Validate single SELECT/UNION query via sqlglot and enforce branch_id filter when scoped."""
    cleaned = raw_sql.strip()
    fence_match = re.search(r"```(?:sql)?\s*(.*?)```", cleaned, flags=re.IGNORECASE | re.DOTALL)
    if fence_match:
        cleaned = fence_match.group(1).strip()
    cleaned = cleaned.rstrip(";").strip()
    if not cleaned:
        raise SqlGuardrailError("Empty SQL query is not allowed.")

    try:
        statements = sqlglot.parse(cleaned, read="postgres")
    except sqlglot.errors.ParseError as exc:
        raise SqlGuardrailError(f"Invalid SQL syntax: {exc}") from exc

    if len(statements) != 1 or statements[0] is None:
        raise SqlGuardrailError("Only a single SQL statement is allowed.")

    ast = statements[0]
    if not isinstance(ast, (exp.Select, exp.Union)):
        raise SqlGuardrailError("Only SELECT queries are permitted.")

    for node in ast.walk():
        if isinstance(node, FORBIDDEN_AST_TYPES):
            raise SqlGuardrailError(f"Forbidden SQL operation: {type(node).__name__}")
        if type(node).__name__.lower() in {"truncatetable", "copy"}:
            raise SqlGuardrailError(f"Forbidden SQL operation: {type(node).__name__}")
        if isinstance(node, exp.Column) and node.name.lower() in FORBIDDEN_COLUMNS:
            raise SqlGuardrailError(f"Access to sensitive column '{node.name}' is forbidden.")
        if isinstance(node, exp.Table) and node.name.lower() in FORBIDDEN_TABLES:
            raise SqlGuardrailError(f"Access to system table '{node.name}' is forbidden.")

    if branch_id and branch_id.upper() != "ALL":
        if not _is_valid_uuid(branch_id):
            raise SqlGuardrailError("Invalid branch_id UUID.")
        _scope_tables_to_branch(ast, branch_id)

    if ast.args.get("limit") is None:
        ast = ast.limit(100)

    return ast.sql(dialect="postgres")


_engine: Engine | None = None


def get_readonly_engine() -> Engine:
    global _engine
    if _engine is None:
        settings = get_settings()
        _engine = create_engine(
            settings.sqlalchemy_database_url,
            pool_pre_ping=True,
            pool_size=5,
            max_overflow=5,
        )
    return _engine


def _serialize_value(val: Any) -> Any:
    if isinstance(val, Decimal):
        return int(val) if val == val.to_integral_value() else float(val)
    if isinstance(val, UUID):
        return str(val)
    if isinstance(val, (datetime, date)):
        return val.isoformat()
    return val


def execute_readonly_sql(
    sql: str, branch_id: str | None = None
) -> tuple[str, list[dict[str, Any]]]:
    """Validate SQL and execute inside a PostgreSQL READ ONLY transaction."""
    safe_sql = validate_and_scope_sql(sql, branch_id=branch_id)
    engine = get_readonly_engine()

    with engine.connect() as conn:
        conn.execute(text("SET TRANSACTION READ ONLY"))
        conn.execute(text("SET LOCAL statement_timeout = '5000'"))
        result = conn.execute(text(safe_sql))
        columns = list(result.keys())
        rows = [
            {col: _serialize_value(val) for col, val in zip(columns, row, strict=False)}
            for row in result.fetchall()
        ]
        conn.rollback()

    return safe_sql, rows
