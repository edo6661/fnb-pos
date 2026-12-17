import re
from dataclasses import dataclass

from sqlalchemy import text
from sqlalchemy.exc import SQLAlchemyError

from app.sql_guardrail import get_readonly_engine

ALL_BRANCH_CUES = (
    "semua cabang",
    "seluruh cabang",
    "all branches",
    "per cabang",
    "masing-masing cabang",
    "tiap cabang",
    "setiap cabang",
    "bandingkan",
    "compare",
)

GENERIC_BRANCH_TOKENS = {
    "cabang",
    "branch",
    "kopinusa",
    "outlet",
    "store",
    "toko",
    "kn",
}


@dataclass(frozen=True)
class BranchInfo:
    id: str
    code: str
    name: str


@dataclass(frozen=True)
class BranchScopeResolution:
    branch_id: str
    trace_note: str | None = None


def load_active_branches() -> list[BranchInfo]:
    """Load active branches via read-only engine; return empty list if DB is unavailable."""
    try:
        engine = get_readonly_engine()
        with engine.connect() as conn:
            conn.execute(text("SET TRANSACTION READ ONLY"))
            rows = conn.execute(
                text("SELECT id::text AS id, code, name FROM branches WHERE is_active = true")
            ).fetchall()
            conn.rollback()
        return [BranchInfo(id=str(r[0]), code=str(r[1]), name=str(r[2])) for r in rows]
    except (SQLAlchemyError, Exception):
        return []


def _branch_tokens(branch: BranchInfo) -> set[str]:
    tokens: set[str] = set()
    code_lower = branch.code.strip().lower()
    if code_lower:
        tokens.add(code_lower)
    for raw in re.split(r"[^a-z0-9]+", f"{branch.code} {branch.name}".lower()):
        if len(raw) >= 2 and raw not in GENERIC_BRANCH_TOKENS:
            tokens.add(raw)
    return tokens


def _match_branches_in_text(prompt: str, branches: list[BranchInfo]) -> list[BranchInfo]:
    lower = prompt.lower()
    matched: list[BranchInfo] = []
    for branch in branches:
        tokens = _branch_tokens(branch)
        if any(re.search(rf"\b{re.escape(tok)}\b", lower) for tok in tokens):
            matched.append(branch)
    return matched


def _detect_override(
    text_prompt: str,
    branches: list[BranchInfo],
    source_label: str,
) -> BranchScopeResolution | None:
    lower = text_prompt.lower()
    matched = _match_branches_in_text(text_prompt, branches)

    if any(cue in lower for cue in ALL_BRANCH_CUES) or len(matched) >= 2:
        return BranchScopeResolution(
            branch_id="ALL",
            trace_note=f"Branch Scope: ALL (cross-branch {source_label})",
        )

    if len(matched) == 1:
        branch = matched[0]
        return BranchScopeResolution(
            branch_id=branch.id,
            trace_note=f"Branch Scope: {branch.name} (from {source_label})",
        )

    return None


def resolve_branch_scope(
    prompt: str,
    default_branch_id: str,
    history: list[dict[str, str]] | None = None,
    branches: list[BranchInfo] | None = None,
) -> BranchScopeResolution:
    """Resolve effective branch_id from prompt, recent user history, or UI default."""
    active_branches = branches if branches is not None else load_active_branches()

    direct = _detect_override(prompt, active_branches, "prompt")
    if direct is not None:
        if direct.branch_id == default_branch_id:
            return BranchScopeResolution(branch_id=default_branch_id, trace_note=None)
        return direct

    if history:
        for item in reversed(history):
            if item.get("role") == "user":
                content = str(item.get("content", "")).strip()
                if content:
                    from_history = _detect_override(content, active_branches, "history")
                    if from_history is not None:
                        if from_history.branch_id == default_branch_id:
                            return BranchScopeResolution(
                                branch_id=default_branch_id, trace_note=None
                            )
                        return from_history

    return BranchScopeResolution(branch_id=default_branch_id, trace_note=None)
