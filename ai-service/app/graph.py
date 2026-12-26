import json
import logging
import re
from typing import Any, Literal, TypedDict

from langchain_core.messages import HumanMessage, SystemMessage
from langchain_google_genai import ChatGoogleGenerativeAI
from langgraph.graph import END, StateGraph
from sqlalchemy.exc import SQLAlchemyError

from app.branch_scope import resolve_branch_scope
from app.config import get_settings
from app.fake_llm import (
    backup_unsupported_answer,
    classify_intent_heuristic,
    format_fake_response,
    generate_fake_sql,
    match_backup_query,
)
from app.schema_context import DB_SCHEMA_SUMMARY
from app.schemas import ActionCardPayload, ChartPayload, ChartSeries, ChatResponse
from app.sql_guardrail import SqlGuardrailError, execute_readonly_sql

logger = logging.getLogger(__name__)

ACTIONABLE_TOPICS = {"low_stock", "slow_menu"}
BACKUP_TRACE = "Main AI unavailable: switched to backup assistant"
MAX_SQL_ATTEMPTS = 3


class CopilotState(TypedDict, total=False):
    backup: bool
    prompt: str
    branch_id: str
    effective_branch_id: str
    language: Literal["id", "en"]
    effective_language: Literal["id", "en"]
    history: list[dict[str, str]]
    intent: Literal["analytics", "out_of_scope"]
    topic: str
    generated_sql: str
    validated_sql: str | None
    rows: list[dict[str, Any]]
    sql_error: str | None
    attempts: int
    trace: list[str]
    answer: str
    chart: ChartPayload | None
    action_card: ActionCardPayload | None
    fallback: bool


def _extract_text(content: Any) -> str:
    """Normalize LangChain AIMessage content (str or Gemini content-block list) to plain text."""
    if isinstance(content, str):
        return content.strip()
    if isinstance(content, list):
        parts: list[str] = []
        for item in content:
            if isinstance(item, str):
                parts.append(item)
            elif isinstance(item, dict) and "text" in item:
                parts.append(str(item["text"]))
        return "\n".join(parts).strip()
    return str(content).strip()


def _strip_markdown_fences(raw: str) -> str:
    cleaned = raw.strip()
    fence_match = re.search(r"```(?:sql)?\s*(.*?)```", cleaned, flags=re.IGNORECASE | re.DOTALL)
    if fence_match:
        return fence_match.group(1).strip()
    return cleaned.strip("`").strip()


_EXPLICIT_EN_PATTERNS = (
    r"\bin\s+english\b",
    r"\benglish\s+(?:please|only)\b",
    r"\bbahasa\s+inggris\b",
    r"\bpakai\s+(?:bahasa\s+)?inggris\b",
    r"\breply\s+in\s+english\b",
    r"\banswer\s+in\s+english\b",
)

_EXPLICIT_ID_PATTERNS = (
    r"\bbahasa\s+indonesia\b",
    r"\bin\s+indonesian\b",
    r"\bpakai\s+(?:bahasa\s+)?indo(?:nesia)?\b",
    r"\bpake\s+(?:bahasa\s+)?indo(?:nesia)?\b",
    r"\bbahasa\s+indo\b",
)

_ID_MARKERS = frozenset(
    {
        "apa",
        "apakah",
        "berapa",
        "bagaimana",
        "gimana",
        "mengapa",
        "kenapa",
        "siapa",
        "mana",
        "kapan",
        "cabang",
        "omzet",
        "omset",
        "laba",
        "kotor",
        "stok",
        "kritis",
        "hari",
        "terakhir",
        "minggu",
        "bulan",
        "ini",
        "itu",
        "yang",
        "dan",
        "atau",
        "untuk",
        "dari",
        "pada",
        "dengan",
        "tanpa",
        "tolong",
        "tampilkan",
        "cek",
        "lihat",
        "bandingkan",
        "kalo",
        "kalau",
        "dong",
        "ya",
        "nya",
        "penjualan",
        "transaksi",
        "kasir",
        "laris",
        "sepi",
        "sarankan",
        "jawab",
        "pakai",
        "saja",
        "sih",
    }
)

_EN_MARKERS = frozenset(
    {
        "what",
        "which",
        "how",
        "why",
        "who",
        "where",
        "when",
        "show",
        "check",
        "compare",
        "list",
        "get",
        "give",
        "tell",
        "revenue",
        "gross",
        "profit",
        "sales",
        "branch",
        "branches",
        "stock",
        "low",
        "critical",
        "last",
        "days",
        "day",
        "week",
        "month",
        "today",
        "this",
        "that",
        "the",
        "and",
        "or",
        "for",
        "from",
        "with",
        "without",
        "please",
        "transactions",
        "cashier",
        "top",
        "slow",
        "best",
        "selling",
        "anomalies",
        "anomaly",
        "investigate",
        "summary",
        "in",
        "of",
        "is",
        "are",
    }
)


def detect_prompt_language(prompt: str, fallback: Literal["id", "en"]) -> Literal["id", "en"]:
    """Detect user prompt language ('id' or 'en'), falling back to UI locale only if ambiguous."""
    lower = prompt.lower()
    if any(re.search(pat, lower) for pat in _EXPLICIT_EN_PATTERNS):
        return "en"
    if any(re.search(pat, lower) for pat in _EXPLICIT_ID_PATTERNS):
        return "id"

    tokens = re.findall(r"[a-z]+", lower)
    id_score = sum(1 for tok in tokens if tok in _ID_MARKERS)
    en_score = sum(1 for tok in tokens if tok in _EN_MARKERS)
    if id_score > en_score:
        return "id"
    if en_score > id_score:
        return "en"
    return fallback


def _get_llm() -> ChatGoogleGenerativeAI:
    settings = get_settings()
    return ChatGoogleGenerativeAI(
        model=settings.gemini_model,
        google_api_key=settings.gemini_api_key,
        temperature=0,
        max_retries=1,
        # leaves room for the backup answer inside the gateway's 25 s limit
        timeout=10,
    )


def _format_history(history: list[dict[str, str]] | None, limit: int = 6) -> str:
    if not history:
        return ""
    lines: list[str] = []
    for item in history[-limit:]:
        role = "User" if item.get("role") == "user" else "Assistant"
        content = str(item.get("content", "")).strip()
        if content:
            if len(content) > 600:
                content = content[:600] + "..."
            lines.append(f"{role}: {content}")
    return "\n".join(lines)


def intent_router_node(state: CopilotState) -> CopilotState:
    prompt = state["prompt"]
    history = state.get("history") or []
    history_text = _format_history(history)
    trace = list(state.get("trace", []))
    settings = get_settings()
    effective_language = state.get("effective_language") or detect_prompt_language(
        prompt, state["language"]
    )

    if settings.use_fake_llm:
        intent = classify_intent_heuristic(prompt, has_history=bool(history))
    else:
        try:
            llm = _get_llm()
            human_content = (
                f"Recent conversation:\n{history_text}\n\nCurrent user message: {prompt}"
                if history_text
                else prompt
            )
            msg = llm.invoke(
                [
                    SystemMessage(
                        content=(
                            "Classify if the user message is about KopiNusa F&B store operations "
                            "(sales, profit, revenue, void, stock, menu, branches, shifts, audit) "
                            "OR is a follow-up request to a previous store analytics turn "
                            "(e.g. changing language, translating, breaking down by day/branch, "
                            "clarifying). Reply with exactly one word: ANALYTICS or OUT_OF_SCOPE."
                        )
                    ),
                    HumanMessage(content=human_content),
                ]
            )
            text = _extract_text(msg.content).upper()
            intent = "out_of_scope" if "OUT_OF_SCOPE" in text else "analytics"
        except Exception as exc:
            _log_llm_failure(exc)
            trace.append(BACKUP_TRACE)
            return {
                "intent": "analytics",
                "effective_language": effective_language,
                "trace": trace,
                "attempts": 0,
                "backup": True,
            }

    trace.append(f"Intent Router: {intent}")
    return {
        "intent": intent,
        "effective_language": effective_language,
        "trace": trace,
        "attempts": 0,
    }


def out_of_scope_node(state: CopilotState) -> CopilotState:
    effective_language = state.get("effective_language") or state["language"]
    is_id = effective_language == "id"
    trace = list(state.get("trace", []))
    trace.append("Out-of-Scope Guard: politely redirected")
    answer = (
        "Maaf, saya adalah AI Store Manager Copilot untuk analitik operasional KopiNusa. "
        "Silakan tanyakan seputar omzet, laba kotor, anomali void, stok kritis, atau performa menu."
        if is_id
        else "Sorry, I am the AI Store Manager Copilot for KopiNusa store operations. "
        "Please ask about revenue, gross profit, void anomalies, low stock, or menu performance."
    )
    return {
        "answer": answer,
        "trace": trace,
        "validated_sql": None,
        "chart": None,
        "action_card": None,
        "fallback": False,
    }


def _log_llm_failure(exc: Exception) -> None:
    logger.warning("LLM call failed, using backup assistant: %s", str(exc)[:300])


def _backup_sql(prompt: str, branch_id: str, trace: list[str]) -> CopilotState:
    """Pick a fixed query for the question. One attempt: retrying cannot change it."""
    matched = match_backup_query(prompt)
    if matched is None:
        trace.append("Backup Assistant: question not supported")
        return {
            "effective_branch_id": branch_id,
            "topic": "unsupported",
            "backup": True,
            "trace": trace,
        }
    topic, sql = matched
    trace.append(f"Backup Assistant: fixed query for {topic}")
    return {
        "effective_branch_id": branch_id,
        "generated_sql": sql,
        "topic": topic,
        "attempts": MAX_SQL_ATTEMPTS,
        "sql_error": None,
        "backup": True,
        "trace": trace,
    }


def sql_generator_node(state: CopilotState) -> CopilotState:
    settings = get_settings()
    prompt = state["prompt"]
    history_text = _format_history(state.get("history"))
    trace = list(state.get("trace", []))
    branch_id = state.get("effective_branch_id")
    if not branch_id:
        resolution = resolve_branch_scope(
            prompt=prompt,
            default_branch_id=state["branch_id"],
            history=state.get("history"),
        )
        branch_id = resolution.branch_id
        if resolution.trace_note:
            trace.append(resolution.trace_note)

    attempts = state.get("attempts", 0) + 1
    sql_error = state.get("sql_error")

    if state.get("backup"):
        return _backup_sql(prompt, branch_id, trace)

    if settings.use_fake_llm:
        topic, sql = generate_fake_sql(prompt)
        trace.append(f"Read-Only SQL Generator (attempt {attempts}): {topic}")
        return {
            "effective_branch_id": branch_id,
            "generated_sql": sql,
            "topic": topic,
            "attempts": attempts,
            "trace": trace,
        }

    error_hint = f"\nPrevious SQL failed with error: {sql_error}. Fix it." if sql_error else ""
    branch_hint = (
        f"Filter branch-scoped tables by branch_id = '{branch_id}'."
        if branch_id.upper() != "ALL"
        else "Aggregate across all branches."
    )
    human_content = (
        f"Conversation history:\n{history_text}\n\n"
        "Current question (if this is a language/format follow-up, "
        f"re-run the relevant query from history): {prompt}"
        if history_text
        else prompt
    )
    try:
        llm = _get_llm()
        msg = llm.invoke(
            [
                SystemMessage(
                    content=(
                        f"{DB_SCHEMA_SUMMARY}\n"
                        "Generate ONE PostgreSQL SELECT query only. No markdown fences, "
                        f"no explanation, no semicolons. {branch_hint}{error_hint}"
                    )
                ),
                HumanMessage(content=human_content),
            ]
        )
        raw = _strip_markdown_fences(_extract_text(msg.content))
        trace.append(f"Read-Only SQL Generator (attempt {attempts}): LLM SQL")
        return {
            "effective_branch_id": branch_id,
            "generated_sql": raw,
            "topic": "gemini_sql",
            "attempts": attempts,
            "trace": trace,
        }
    except Exception as exc:
        _log_llm_failure(exc)
        trace.append(BACKUP_TRACE)
        return _backup_sql(prompt, branch_id, trace)


def sql_guardrail_exec_node(state: CopilotState) -> CopilotState:
    sql = state.get("generated_sql", "")
    branch_id = state.get("effective_branch_id") or state["branch_id"]
    trace = list(state.get("trace", []))

    if not sql:
        return {"sql_error": state.get("sql_error") or "Empty SQL", "trace": trace}

    try:
        safe_sql, rows = execute_readonly_sql(sql, branch_id=branch_id)
        trace.append(f"SQL Guardrail & Execution: OK ({len(rows)} rows)")
        return {
            "validated_sql": safe_sql,
            "rows": rows,
            "sql_error": None,
            "trace": trace,
        }
    except (SqlGuardrailError, SQLAlchemyError) as exc:
        trace.append(f"SQL Guardrail/Exec failed: {exc}")
        return {
            "sql_error": str(exc),
            "trace": trace,
        }


def _auto_chart_from_rows(rows: list[dict[str, Any]], title: str) -> ChartPayload | None:
    if not rows:
        return None
    keys = list(rows[0].keys())
    label_key = next(
        (k for k in keys if isinstance(rows[0][k], str) and "id" not in k.lower()),
        None,
    )
    num_keys = [
        k for k in keys if isinstance(rows[0][k], (int, float)) and not isinstance(rows[0][k], bool)
    ]
    if not label_key or not num_keys:
        return None
    return ChartPayload(
        type="bar",
        title=title,
        labels=[str(r[label_key]) for r in rows[:10]],
        series=[
            ChartSeries(name=k.replace("_", " ").title(), data=[r[k] for r in rows[:10]])
            for k in num_keys[:2]
        ],
    )


def _suggest_action_card(
    prompt: str, branch_id: str, language: Literal["id", "en"]
) -> ActionCardPayload | None:
    """Build the restock/promo card from a fixed query, so ids never come from the LLM."""
    topic, sql = generate_fake_sql(prompt)
    if topic not in ACTIONABLE_TOPICS:
        return None
    try:
        _, rows = execute_readonly_sql(sql, branch_id=branch_id)
    except (SqlGuardrailError, SQLAlchemyError):
        return None
    return format_fake_response(topic, rows, language)[2]


def formatter_node(state: CopilotState) -> CopilotState:
    settings = get_settings()
    language = state.get("effective_language") or state["language"]
    is_id = language == "id"
    trace = list(state.get("trace", []))

    if state.get("topic") == "unsupported":
        return {
            "answer": backup_unsupported_answer(language),
            "trace": trace,
            "validated_sql": None,
            "chart": None,
            "action_card": None,
            "fallback": False,
        }

    if state.get("sql_error"):
        trace.append("Formatter: graceful fallback after max retries")
        answer = (
            "Maaf, saya belum berhasil mengambil data untuk pertanyaan tersebut saat ini. "
            "Coba perjelas pertanyaan atau pilih salah satu prompt cepat."
            if is_id
            else "Sorry, I could not retrieve data for that question right now. "
            "Please refine your question or try one of the quick prompts."
        )
        return {
            "answer": answer,
            "trace": trace,
            "chart": None,
            "action_card": None,
            "fallback": True,
        }

    rows = state.get("rows", [])
    topic = state.get("topic", "branch_revenue")

    if settings.use_fake_llm or topic != "gemini_sql":
        answer, chart, action_card = format_fake_response(topic, rows, language)
        trace.append("Response & Chart Formatter: formatted structured response")
        return {
            "answer": answer,
            "trace": trace,
            "chart": chart,
            "action_card": action_card,
            "fallback": False,
        }

    action_card = _suggest_action_card(
        state["prompt"], state.get("effective_branch_id") or state["branch_id"], language
    )

    # Gemini natural language summary over validated rows
    history_text = _format_history(state.get("history"))
    try:
        llm = _get_llm()
        language_directive = (
            "Anda WAJIB menjawab dalam Bahasa Indonesia."
            if is_id
            else "You MUST reply strictly in English."
        )
        history_block = f"Conversation history:\n{history_text}\n\n" if history_text else ""
        msg = llm.invoke(
            [
                SystemMessage(
                    content=(
                        f"{language_directive} "
                        "Summarize the SQL query results concisely for a coffee shop owner. "
                        "If the user is asking to translate or re-format a previous answer in the "
                        "history, fulfill that request using the history and rows. "
                        "Format IDR currency numbers with Indonesian dot thousand separators "
                        "(e.g. 1.179.475) without 'Rp ' prefix (you may mention IDR if helpful). "
                        "Do not invent numbers outside the rows."
                    )
                ),
                HumanMessage(
                    content=(
                        f"{history_block}Question: {state['prompt']}\n"
                        f"Rows JSON: {json.dumps(rows[:20])}"
                    )
                ),
            ]
        )
        answer = _extract_text(msg.content)
        chart = _auto_chart_from_rows(rows, "Hasil Analitik" if is_id else "Analytics Result")
        trace.append("Response & Chart Formatter: LLM summary")
        return {
            "answer": answer,
            "trace": trace,
            "chart": chart,
            "action_card": action_card,
            "fallback": False,
        }
    except Exception as exc:
        _log_llm_failure(exc)
        answer = (
            f"Ditemukan {len(rows)} baris data untuk pertanyaan Anda."
            if is_id
            else f"Found {len(rows)} rows for your query."
        )
        chart = _auto_chart_from_rows(rows, "Hasil Analitik" if is_id else "Analytics Result")
        trace.append("Response & Chart Formatter: fallback summary")
        return {
            "backup": True,
            "answer": answer,
            "trace": trace,
            "chart": chart,
            "action_card": action_card,
            "fallback": False,
        }


def _route_after_intent(state: CopilotState) -> str:
    return "out_of_scope" if state.get("intent") == "out_of_scope" else "sql_generator"


def _route_after_generator(state: CopilotState) -> str:
    return "formatter" if state.get("topic") == "unsupported" else "sql_guardrail"


def _route_after_guardrail(state: CopilotState) -> str:
    # max 2 self-correction retries => up to 3 total attempts
    if state.get("sql_error") and state.get("attempts", 0) < MAX_SQL_ATTEMPTS:
        return "sql_generator"
    return "formatter"


def build_copilot_graph() -> Any:
    workflow = StateGraph(CopilotState)
    workflow.add_node("intent_router", intent_router_node)
    workflow.add_node("out_of_scope", out_of_scope_node)
    workflow.add_node("sql_generator", sql_generator_node)
    workflow.add_node("sql_guardrail", sql_guardrail_exec_node)
    workflow.add_node("formatter", formatter_node)

    workflow.set_entry_point("intent_router")
    workflow.add_conditional_edges(
        "intent_router",
        _route_after_intent,
        {"out_of_scope": "out_of_scope", "sql_generator": "sql_generator"},
    )
    workflow.add_edge("out_of_scope", END)
    workflow.add_conditional_edges(
        "sql_generator",
        _route_after_generator,
        {"sql_guardrail": "sql_guardrail", "formatter": "formatter"},
    )
    workflow.add_conditional_edges(
        "sql_guardrail",
        _route_after_guardrail,
        {"sql_generator": "sql_generator", "formatter": "formatter"},
    )
    workflow.add_edge("formatter", END)
    return workflow.compile()


copilot_graph = build_copilot_graph()


def run_copilot(
    prompt: str,
    branch_id: str,
    language: Literal["id", "en"],
    history: list[dict[str, str]] | None = None,
) -> ChatResponse:
    effective_language = detect_prompt_language(prompt, language)
    result: CopilotState = copilot_graph.invoke(
        {
            "prompt": prompt,
            "branch_id": branch_id,
            "language": language,
            "effective_language": effective_language,
            "history": history or [],
            "trace": [],
        }
    )
    return ChatResponse(
        answer=result.get("answer", ""),
        trace=result.get("trace", []),
        sql=result.get("validated_sql"),
        chart=result.get("chart"),
        action_card=result.get("action_card"),
        fallback=result.get("fallback", False),
        backup=result.get("backup", False),
    )
