from typing import Any
from unittest.mock import MagicMock, patch

from fastapi.testclient import TestClient

from app.config import get_settings
from app.fake_llm import format_fake_response, match_backup_query
from app.graph import run_copilot
from app.main import app


def test_copilot_requires_service_secret() -> None:
    client = TestClient(app)
    res = client.post("/copilot/chat", json={"prompt": "cek omzet", "branch_id": "ALL"})
    assert res.status_code == 401


def test_out_of_scope_question_is_politely_declined() -> None:
    client = TestClient(app)
    secret = get_settings().ai_service_secret
    res = client.post(
        "/copilot/chat",
        headers={"X-AI-Service-Secret": secret},
        json={
            "prompt": "Bagaimana cuaca di Jakarta hari ini?",
            "branch_id": "ALL",
            "language": "id",
        },
    )
    assert res.status_code == 200
    body = res.json()
    assert body["sql"] is None
    assert body["fallback"] is False
    assert "KopiNusa" in body["answer"]


def test_low_stock_prompt_returns_chart_and_action_card() -> None:
    client = TestClient(app)
    secret = get_settings().ai_service_secret
    mock_rows: list[dict[str, Any]] = [
        {
            "branch_id": "11111111-1111-1111-1111-111111111111",
            "branch_name": "Cabang BSD",
            "product_id": "22222222-2222-2222-2222-222222222222",
            "product_name": "Butter Croissant",
            "stock_qty": 2,
            "low_stock_threshold": 5,
        }
    ]
    with patch(
        "app.graph.execute_readonly_sql",
        return_value=("SELECT * FROM branch_stocks LIMIT 10", mock_rows),
    ):
        res = client.post(
            "/copilot/chat",
            headers={"X-AI-Service-Secret": secret},
            json={
                "prompt": "Cek produk stok kritis & sarankan restock",
                "branch_id": "ALL",
                "language": "id",
            },
        )
    assert res.status_code == 200
    body = res.json()
    assert body["fallback"] is False
    assert body["sql"] is not None
    assert body["chart"] is not None
    assert body["action_card"] is not None
    assert body["action_card"]["type"] == "DRAFT_RESTOCK"
    assert body["action_card"]["payload"]["qty"] == 20


def test_sql_execution_error_triggers_retries_and_graceful_fallback() -> None:
    client = TestClient(app)
    secret = get_settings().ai_service_secret
    with patch("app.graph.execute_readonly_sql", side_effect=ValueError("DB error")) as mocked_exec:
        # SqlGuardrailError is a ValueError; raise SqlGuardrailError specifically
        from app.sql_guardrail import SqlGuardrailError

        mocked_exec.side_effect = SqlGuardrailError("Simulated SQL failure")
        res = client.post(
            "/copilot/chat",
            headers={"X-AI-Service-Secret": secret},
            json={
                "prompt": "Investigate void anomalies this week",
                "branch_id": "ALL",
                "language": "en",
            },
        )
    assert res.status_code == 200
    body = res.json()
    assert mocked_exec.call_count == 3  # initial attempt + 2 self-correction retries
    assert body["fallback"] is True
    assert "refine your question" in body["answer"].lower()


def test_extract_text_handles_gemini_content_block_lists() -> None:
    from app.graph import _extract_text, _strip_markdown_fences

    blocks = [
        {
            "type": "text",
            "text": "```sql\nSELECT id, name FROM branches\n```",
            "extras": {"sig": "x"},
        }
    ]
    extracted = _extract_text(blocks)
    assert _strip_markdown_fences(extracted) == "SELECT id, name FROM branches"


def test_followup_language_request_with_history_is_not_out_of_scope() -> None:
    client = TestClient(app)
    secret = get_settings().ai_service_secret
    mock_rows: list[dict[str, Any]] = [
        {"branch_name": "Cabang Kemang", "total_revenue": 1179475, "gross_profit": 748975}
    ]
    with patch(
        "app.graph.execute_readonly_sql",
        return_value=("SELECT b.name AS branch_name FROM branches b LIMIT 100", mock_rows),
    ):
        res = client.post(
            "/copilot/chat",
            headers={"X-AI-Service-Secret": secret},
            json={
                "prompt": "jawab pakai bahasa indonesia dong",
                "branch_id": "ALL",
                "language": "en",
                "history": [
                    {"role": "user", "content": "cabang kemang revenue seminggu berapa?"},
                    {
                        "role": "assistant",
                        "content": "Kemang revenue for the last 7 days is 1.179.475.",
                    },
                ],
            },
        )
    assert res.status_code == 200
    body = res.json()
    assert "Intent Router: analytics" in body["trace"]
    assert body["sql"] is not None


def test_detect_prompt_language_overrides_ui_locale() -> None:
    from app.graph import detect_prompt_language

    assert detect_prompt_language("What is Cabang Kemang revenue in the last 7 days?", "id") == "en"
    assert detect_prompt_language("Berapa omzet cabang kemang 7 hari terakhir?", "en") == "id"
    assert detect_prompt_language("jawab pakai bahasa inggris", "id") == "en"
    assert detect_prompt_language("reply in Indonesian please", "en") == "id"
    assert detect_prompt_language("KopiNusa?", "en") == "en"


def test_english_prompt_with_id_locale_returns_english_output() -> None:
    client = TestClient(app)
    secret = get_settings().ai_service_secret
    mock_rows: list[dict[str, Any]] = [
        {"branch_name": "Cabang Kemang", "total_revenue": 1179475, "gross_profit": 748975}
    ]
    with patch(
        "app.graph.execute_readonly_sql",
        return_value=("SELECT b.name AS branch_name FROM branches b LIMIT 100", mock_rows),
    ):
        res = client.post(
            "/copilot/chat",
            headers={"X-AI-Service-Secret": secret},
            json={
                "prompt": "What is the total revenue and gross profit for Cabang Kemang?",
                "branch_id": "ALL",
                "language": "id",
            },
        )
    assert res.status_code == 200
    body = res.json()
    assert "gross profit" in body["answer"].lower()
    assert "revenue" in body["answer"].lower()
    assert body["chart"]["title"] == "Top 5 Menu Items (Gross Profit)"


def test_indonesian_prompt_with_en_locale_returns_indonesian_output() -> None:
    client = TestClient(app)
    secret = get_settings().ai_service_secret
    mock_rows: list[dict[str, Any]] = [
        {"branch_name": "Cabang Kemang", "total_revenue": 1179475, "gross_profit": 748975}
    ]
    with patch(
        "app.graph.execute_readonly_sql",
        return_value=("SELECT b.name AS branch_name FROM branches b LIMIT 100", mock_rows),
    ):
        res = client.post(
            "/copilot/chat",
            headers={"X-AI-Service-Secret": secret},
            json={
                "prompt": "Berapa omzet dan laba kotor cabang kemang 7 hari terakhir?",
                "branch_id": "ALL",
                "language": "en",
            },
        )
    assert res.status_code == 200
    body = res.json()
    assert "omzet" in body["answer"].lower()
    assert body["chart"]["title"] == "Omzet 7 Hari per Cabang"


def test_llm_answers_still_offer_a_restock_card_built_from_real_rows() -> None:
    rows: list[dict[str, Any]] = [
        {
            "branch_id": "11111111-1111-1111-1111-111111111111",
            "branch_name": "Cabang BSD",
            "product_id": "22222222-2222-2222-2222-222222222222",
            "product_name": "Butter Croissant",
            "stock_qty": 2,
        }
    ]
    llm = MagicMock()
    llm.invoke.return_value.content = "Stok menipis."
    settings = MagicMock(use_fake_llm=False)
    with (
        patch("app.graph.get_settings", return_value=settings),
        patch("app.graph._get_llm", return_value=llm),
        patch("app.graph.execute_readonly_sql", return_value=("SELECT 1", rows)),
    ):
        reply = run_copilot("Cek stok kritis", "ALL", "id")
        other = run_copilot("Bandingkan omzet cabang", "ALL", "id")

    assert reply.answer == "Stok menipis."
    assert reply.action_card is not None
    assert reply.action_card.payload["productId"] == rows[0]["product_id"]
    assert other.action_card is None


def _run_with_broken_llm(prompt: str, language: Any = "id", failing_call: int = 1) -> Any:
    """Run with an LLM that works until `failing_call`, then raises like Gemini without credit."""
    replies = [MagicMock(content="ANALYTICS"), MagicMock(content="SELECT 1")]
    llm = MagicMock()
    llm.invoke.side_effect = [*replies[: failing_call - 1], RuntimeError("402 RESOURCE_EXHAUSTED")]
    rows: list[dict[str, Any]] = [
        {
            "branch_id": "11111111-1111-1111-1111-111111111111",
            "branch_name": "Cabang BSD",
            "product_id": "22222222-2222-2222-2222-222222222222",
            "product_name": "Butter Croissant",
            "stock_qty": 2,
        }
    ]
    with (
        patch("app.graph.get_settings", return_value=MagicMock(use_fake_llm=False)),
        patch("app.graph._get_llm", return_value=llm),
        patch("app.graph.execute_readonly_sql", return_value=("SELECT 1", rows)) as execute,
    ):
        reply = run_copilot(prompt, "ALL", language)
    return reply, llm.invoke.call_count, execute.call_count


def test_backup_assistant_answers_from_real_rows_when_llm_is_down() -> None:
    for failing_call in (1, 2):
        reply, llm_calls, _ = _run_with_broken_llm(
            "Produk apa yang stoknya menipis atau habis?", failing_call=failing_call
        )
        assert reply.backup is True
        assert reply.fallback is False
        assert "Butter Croissant" in reply.answer
        assert reply.action_card is not None
        assert llm_calls == failing_call  # no pointless retries


def test_backup_assistant_admits_what_it_cannot_answer() -> None:
    for prompt in ("Siapa kasir terbaik bulan ini?", "Bagaimana cuaca hari ini?"):
        reply, _, queries = _run_with_broken_llm(prompt)
        assert reply.backup is True
        assert "AI utama" in reply.answer
        assert reply.chart is None
        assert reply.sql is None
        assert queries == 0

    reply, _, _ = _run_with_broken_llm("Who is the best cashier?", "en")
    assert "main AI" in reply.answer


def test_failed_llm_summary_keeps_the_rows_and_is_marked_as_backup() -> None:
    reply, _, _ = _run_with_broken_llm("Stok croissant berapa?", failing_call=3)
    assert reply.backup is True
    assert reply.chart is not None


def test_quick_prompts_all_work_on_the_backup_assistant() -> None:
    prompts = {
        "Analisa anomali void shift malam 7 hari terakhir": "void_anomaly",
        "Produk apa yang stoknya menipis atau habis?": "low_stock",
        "Top 5 menu dengan gross profit tertinggi 30 hari terakhir": "top_menu",
        "Bandingkan omzet dan profit Cabang BSD vs Cabang Kemang": "branch_revenue",
        "Analyze night-shift void anomalies over the last 7 days": "void_anomaly",
        "Which products are low on stock or out of stock?": "low_stock",
        "Top 5 menu items by gross profit in the last 30 days": "top_menu",
        "Compare revenue and profit between Cabang BSD and Cabang Kemang": "branch_revenue",
    }
    for prompt, topic in prompts.items():
        matched = match_backup_query(prompt)
        assert matched is not None, prompt
        assert matched[0] == topic


def test_offline_answers_name_every_branch_and_count_voids_not_rows() -> None:
    revenue, _, _ = format_fake_response(
        "branch_revenue",
        [
            {"branch_name": "BSD", "total_revenue": 1922470, "total_orders": 26},
            {"branch_name": "Kemang", "total_revenue": 900000, "total_orders": 12},
        ],
        "id",
    )
    assert "**BSD**: 1.922.470 (26 transaksi)" in revenue
    assert "**Kemang**: 900.000 (12 transaksi)" in revenue

    voids, _, _ = format_fake_response(
        "void_anomaly",
        [
            {"branch_name": "BSD", "cashier_name": "A", "void_count": 6, "voided_amount": 541200},
            {"branch_name": "Kemang", "cashier_name": "B", "void_count": 1, "voided_amount": 1000},
        ],
        "id",
    )
    assert "7 transaksi VOID" in voids
