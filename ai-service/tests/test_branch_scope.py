from typing import Any
from unittest.mock import patch

from fastapi.testclient import TestClient

from app.branch_scope import BranchInfo, resolve_branch_scope
from app.config import get_settings
from app.main import app

KEMANG_ID = "11111111-1111-1111-1111-111111111111"
BSD_ID = "22222222-2222-2222-2222-222222222222"
MENTENG_ID = "33333333-3333-3333-3333-333333333333"

SAMPLE_BRANCHES = [
    BranchInfo(id=KEMANG_ID, code="KN-KMG", name="Cabang Kemang"),
    BranchInfo(id=BSD_ID, code="KN-BSD", name="Cabang BSD"),
    BranchInfo(id=MENTENG_ID, code="KN-MTG", name="Cabang Menteng"),
]


def test_explicit_bsd_prompt_overrides_kemang_default() -> None:
    res = resolve_branch_scope(
        prompt="kalo cabang bsd?",
        default_branch_id=KEMANG_ID,
        branches=SAMPLE_BRANCHES,
    )
    assert res.branch_id == BSD_ID
    assert res.trace_note == "Branch Scope: Cabang BSD (from prompt)"


def test_all_branches_cue_overrides_kemang_default() -> None:
    res = resolve_branch_scope(
        prompt="bandingkan omzet semua cabang",
        default_branch_id=KEMANG_ID,
        branches=SAMPLE_BRANCHES,
    )
    assert res.branch_id == "ALL"
    assert res.trace_note == "Branch Scope: ALL (cross-branch prompt)"


def test_two_branches_in_prompt_resolves_to_all() -> None:
    res = resolve_branch_scope(
        prompt="bandingkan kemang dan menteng 7 hari terakhir",
        default_branch_id=KEMANG_ID,
        branches=SAMPLE_BRANCHES,
    )
    assert res.branch_id == "ALL"
    assert res.trace_note == "Branch Scope: ALL (cross-branch prompt)"


def test_prompt_without_branch_keeps_default_branch() -> None:
    res = resolve_branch_scope(
        prompt="revenue 7 hari terakhir",
        default_branch_id=KEMANG_ID,
        branches=SAMPLE_BRANCHES,
    )
    assert res.branch_id == KEMANG_ID
    assert res.trace_note is None


def test_followup_preserves_bsd_override_from_history() -> None:
    res = resolve_branch_scope(
        prompt="jawab pakai bahasa indonesia dong",
        default_branch_id=KEMANG_ID,
        history=[
            {"role": "user", "content": "kalo cabang bsd?"},
            {"role": "assistant", "content": "BSD 7-day revenue is 950.000."},
        ],
        branches=SAMPLE_BRANCHES,
    )
    assert res.branch_id == BSD_ID
    assert res.trace_note == "Branch Scope: Cabang BSD (from history)"


def test_copilot_graph_passes_resolved_branch_id_to_guardrail() -> None:
    client = TestClient(app)
    secret = get_settings().ai_service_secret
    mock_rows: list[dict[str, Any]] = [
        {"branch_name": "Cabang BSD", "total_revenue": 950000, "gross_profit": 600000}
    ]
    with (
        patch("app.branch_scope.load_active_branches", return_value=SAMPLE_BRANCHES),
        patch(
            "app.graph.execute_readonly_sql",
            return_value=("SELECT b.name FROM branches b LIMIT 100", mock_rows),
        ) as mocked_exec,
    ):
        res = client.post(
            "/copilot/chat",
            headers={"X-AI-Service-Secret": secret},
            json={
                "prompt": "kalo cabang bsd?",
                "branch_id": KEMANG_ID,
                "language": "id",
            },
        )
    assert res.status_code == 200
    assert mocked_exec.call_args.kwargs["branch_id"] == BSD_ID
    body = res.json()
    assert "Branch Scope: Cabang BSD (from prompt)" in body["trace"]
