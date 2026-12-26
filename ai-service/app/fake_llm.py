import re
from typing import Any, Literal

from app.schemas import ActionCardPayload, ChartPayload, ChartSeries

OUT_OF_SCOPE_KEYWORDS = (
    "cuaca",
    "weather",
    "presiden",
    "president",
    "sepak bola",
    "football",
    "bitcoin",
    "crypto",
    "python code",
    "resep masakan",
    "horoscope",
    "joke",
)

ANALYTICS_KEYWORDS = (
    "omzet",
    "revenue",
    "profit",
    "laba",
    "margin",
    "hpp",
    "void",
    "anomali",
    "anomaly",
    "stok",
    "stock",
    "restock",
    "menu",
    "laris",
    "sepi",
    "slow",
    "top",
    "cabang",
    "branch",
    "shift",
    "kas",
    "cash",
    "transaksi",
    "transaction",
    "penjualan",
    "sales",
    "promo",
    "diskon",
    "discount",
    "kopi",
    "order",
)


# same WIB calendar-day window as the dashboard, so both show the same totals
_WIB_DATE = "(COALESCE({ts}, o.created_at) AT TIME ZONE 'Asia/Jakarta')::date"
_WIB_TODAY = "(CURRENT_TIMESTAMP AT TIME ZONE 'Asia/Jakarta')::date"


def _last_days(days: int, ts: str = "o.paid_at") -> str:
    return f"{_WIB_DATE.format(ts=ts)} >= {_WIB_TODAY} - INTERVAL '{days - 1} days'"


def _idr(amount: Any) -> str:
    return f"{int(amount or 0):,}".replace(",", ".")


def classify_intent_heuristic(
    prompt: str, has_history: bool = False
) -> Literal["analytics", "out_of_scope"]:
    lower = prompt.lower()
    if any(k in lower for k in OUT_OF_SCOPE_KEYWORDS) and not any(
        k in lower for k in ANALYTICS_KEYWORDS
    ):
        return "out_of_scope"
    if any(k in lower for k in ANALYTICS_KEYWORDS):
        return "analytics"
    # follow-up instructions in an active conversation (e.g. language switch, breakdown)
    if has_history:
        return "analytics"
    # default to out_of_scope only when clearly unrelated; short store queries still run
    if len(lower.split()) <= 2:
        return "analytics"
    return "out_of_scope"


def generate_fake_sql(prompt: str) -> tuple[str, str]:
    """Return (intent_topic, sql) for deterministic offline/demo mode."""
    lower = prompt.lower()

    if "void" in lower or "anomali" in lower or "anomaly" in lower:
        return (
            "void_anomaly",
            f"""
            SELECT b.name AS branch_name,
                   COALESCE(u.full_name, 'Unknown') AS cashier_name,
                   COUNT(*) AS void_count,
                   COALESCE(SUM(o.grand_total), 0) AS voided_amount
            FROM orders o
            JOIN branches b ON b.id = o.branch_id
            LEFT JOIN users u ON u.id = o.cashier_id
            WHERE o.status = 'VOIDED'
              AND {_last_days(7, ts='o.voided_at')}
            GROUP BY b.name, u.full_name
            ORDER BY void_count DESC, voided_amount DESC
            LIMIT 10
            """.strip(),
        )

    if "stok" in lower or "stock" in lower or "restock" in lower or "kritis" in lower:
        return (
            "low_stock",
            """
            SELECT bs.branch_id,
                   b.name AS branch_name,
                   p.id AS product_id,
                   p.name AS product_name,
                   bs.stock_qty,
                   p.low_stock_threshold
            FROM branch_stocks bs
            JOIN branches b ON b.id = bs.branch_id
            JOIN products p ON p.id = bs.product_id
            WHERE p.is_active = TRUE
              AND bs.stock_qty <= p.low_stock_threshold
            ORDER BY bs.stock_qty ASC, p.name ASC
            LIMIT 10
            """.strip(),
        )

    if "sepi" in lower or "slow" in lower or "promo" in lower or "diskon" in lower:
        return (
            "slow_menu",
            f"""
            SELECT p.id AS product_id,
                   p.name AS product_name,
                   COALESCE(SUM(oi.qty) FILTER (WHERE o.id IS NOT NULL), 0) AS qty_sold,
                   COALESCE(SUM(oi.line_total) FILTER (WHERE o.id IS NOT NULL), 0)
                       AS total_revenue
            FROM products p
            LEFT JOIN order_items oi ON oi.product_id = p.id
            LEFT JOIN orders o ON o.id = oi.order_id AND o.status = 'PAID'
                 AND {_last_days(30)}
            WHERE p.is_active = TRUE
            GROUP BY p.id, p.name
            ORDER BY qty_sold ASC, p.name ASC
            LIMIT 5
            """.strip(),
        )

    if "laris" in lower or "top" in lower or "terlaris" in lower or "gross profit" in lower:
        return (
            "top_menu",
            f"""
            SELECT oi.product_name_snapshot,
                   SUM(oi.qty) AS qty_sold,
                   SUM(oi.line_total) AS total_revenue,
                   SUM(oi.line_total - (oi.qty * oi.unit_cost_price)) AS gross_profit
            FROM order_items oi
            JOIN orders o ON o.id = oi.order_id
            WHERE o.status = 'PAID'
              AND {_last_days(30)}
            GROUP BY oi.product_name_snapshot
            ORDER BY gross_profit DESC, total_revenue DESC
            LIMIT 5
            """.strip(),
        )

    if "shift" in lower or "kas" in lower or "variance" in lower or "selisih" in lower:
        return (
            "shift_variance",
            """
            SELECT b.name AS branch_name,
                   TO_CHAR(s.opened_at AT TIME ZONE 'Asia/Jakarta', 'YYYY-MM-DD') AS shift_date,
                   s.expected_cash,
                   COALESCE(s.actual_cash, 0) AS actual_cash,
                   COALESCE(s.variance, 0) AS variance
            FROM shifts s
            JOIN branches b ON b.id = s.branch_id
            WHERE s.status = 'CLOSED'
            ORDER BY s.closed_at DESC
            LIMIT 7
            """.strip(),
        )

    # default: branch revenue & profit comparison (7 days)
    return (
        "branch_revenue",
        f"""
        SELECT b.name AS branch_name,
               COUNT(DISTINCT o.id) AS total_orders,
               COALESCE(SUM(o.grand_total), 0) AS total_revenue,
               COALESCE(SUM(o.subtotal - o.discount_amount), 0) AS net_sales
        FROM orders o
        JOIN branches b ON b.id = o.branch_id
        WHERE o.status = 'PAID'
          AND {_last_days(7)}
        GROUP BY b.name
        ORDER BY total_revenue DESC
        LIMIT 10
        """.strip(),
    )


# generate_fake_sql guesses from loose substrings and defaults to revenue. When it stands in for
# the real LLM, a topic only counts if the question clearly names it.
_BACKUP_TOPIC_PATTERNS = {
    "void_anomaly": r"\b(void|anomali|anomaly|anomalies)\b",
    "low_stock": r"\b(stok|stoknya|stock|restock)\b",
    "slow_menu": r"\b(sepi|slow|promo)\b",
    "top_menu": r"\b(laris|terlaris|gross profit)\b|\btop\s+(\d+\s+)?(menu|produk|product|item)",
    "shift_variance": r"\b(selisih|variance)\b",
    "branch_revenue": r"\b(omzet|omset|revenue|penjualan|sales)\b",
}


def match_backup_query(prompt: str) -> tuple[str, str] | None:
    """Return (topic, sql) only for questions the built-in assistant can really answer."""
    topic, sql = generate_fake_sql(prompt)
    return (topic, sql) if re.search(_BACKUP_TOPIC_PATTERNS[topic], prompt.lower()) else None


def backup_unsupported_answer(language: Literal["id", "en"]) -> str:
    if language == "id":
        return (
            "Pertanyaan ini butuh AI utama, yang sedang tidak tersedia. "
            "Untuk sementara saya bisa menjawab tentang **omzet cabang**, **anomali void**, "
            "**stok menipis**, **menu terlaris**, **menu sepi**, dan **selisih kas shift**."
        )
    return (
        "This question needs the main AI, which is unavailable right now. "
        "For now I can answer about **branch revenue**, **void anomalies**, **low stock**, "
        "**top menu items**, **slow menu items**, "
        "and **shift cash variance**."
    )


def format_fake_response(
    topic: str,
    rows: list[dict[str, Any]],
    language: Literal["id", "en"],
) -> tuple[str, ChartPayload | None, ActionCardPayload | None]:
    is_id = language == "id"

    if not rows:
        answer = (
            "Belum ada data transaksi yang cocok untuk pertanyaan ini pada periode yang dipilih."
            if is_id
            else "No matching transaction data was found for this query in the selected period."
        )
        return answer, None, None

    if topic == "void_anomaly":
        top = rows[0]
        b_name = str(top.get("branch_name", "-"))
        c_name = str(top.get("cashier_name", "-"))
        v_count = int(top.get("void_count", 0))
        v_amt = int(top.get("voided_amount", 0))
        total_voids = sum(int(r.get("void_count", 0)) for r in rows)
        answer = (
            f"Ada **{total_voids} transaksi VOID** dalam 7 hari terakhir. "
            f"Terbanyak di **{b_name}** oleh kasir **{c_name}** "
            f"sebanyak **{v_count} transaksi** (total {_idr(v_amt)})."
            if is_id
            else f"There were **{total_voids} VOID transactions** in the last 7 days. "
            f"Highest at **{b_name}** by cashier **{c_name}** "
            f"with **{v_count} transactions** (total {_idr(v_amt)})."
        )
        chart = ChartPayload(
            type="bar",
            title="Void Transaksi (7 Hari)" if is_id else "Voided Orders (7 Days)",
            labels=[f"{r.get('branch_name')} ({r.get('cashier_name')})" for r in rows],
            series=[
                ChartSeries(
                    name="Jumlah Void" if is_id else "Void Count",
                    data=[int(r.get("void_count", 0)) for r in rows],
                )
            ],
        )
        return answer, chart, None

    if topic == "low_stock":
        top = rows[0]
        p_name = str(top.get("product_name", "-"))
        b_name = str(top.get("branch_name", "-"))
        qty = int(top.get("stock_qty", 0))
        many_branches = len({r.get("branch_name") for r in rows}) > 1
        answer = (
            f"Terdeteksi **{len(rows)} item stok kritis**. "
            f"Prioritas utama: **{p_name}** di **{b_name}** tersisa **{qty} pcs**. "
            "Anda dapat langsung membuat draft restock +20 pcs di bawah."
            if is_id
            else f"Detected **{len(rows)} low-stock items**. "
            f"Top priority: **{p_name}** at **{b_name}** has **{qty} pcs** left. "
            "You can create a +20 pcs restock draft below."
        )
        chart = ChartPayload(
            type="bar",
            title="Stok Kritis" if is_id else "Low Stock Items",
            labels=[
                f"{r.get('product_name')} ({r.get('branch_name')})"
                if many_branches
                else str(r.get("product_name", "-"))
                for r in rows
            ],
            series=[
                ChartSeries(
                    name="Sisa Stok" if is_id else "Remaining Stock",
                    data=[int(r.get("stock_qty", 0)) for r in rows],
                )
            ],
        )
        action = ActionCardPayload(
            actionKey=f"restock-{top.get('branch_id')}-{top.get('product_id')}-20",
            type="DRAFT_RESTOCK",
            label="Buat Draft Restock (+20 pcs)" if is_id else "Create Restock Draft (+20 pcs)",
            description=(
                f"Tambah +20 pcs stok {p_name} di {b_name}"
                if is_id
                else f"Add +20 pcs stock for {p_name} at {b_name}"
            ),
            payload={
                "branchId": str(top.get("branch_id")),
                "productId": str(top.get("product_id")),
                "productName": p_name,
                "qty": 20,
                "notes": "AI Copilot low-stock restock",
            },
        )
        return answer, chart, action

    if topic == "slow_menu":
        top = rows[0]
        p_name = str(top.get("product_name", "-"))
        qty_sold = int(top.get("qty_sold", 0))
        answer = (
            f"Menu paling lambat terjual 30 hari terakhir adalah **{p_name}** "
            f"({qty_sold} pcs terjual). Disarankan mengaktifkan promo diskon 15%."
            if is_id
            else f"The slowest-moving menu item in the last 30 days is **{p_name}** "
            f"({qty_sold} pcs sold). Consider activating a 15% promo discount."
        )
        chart = ChartPayload(
            type="bar",
            title="Menu Kurang Laris (30 Hari)" if is_id else "Slow-Moving Menu (30 Days)",
            labels=[str(r.get("product_name", "-")) for r in rows],
            series=[
                ChartSeries(
                    name="Qty Terjual" if is_id else "Qty Sold",
                    data=[int(r.get("qty_sold", 0)) for r in rows],
                )
            ],
        )
        action = ActionCardPayload(
            actionKey=f"promo-{top.get('product_id')}-15",
            type="PROMO_DISCOUNT",
            label="Aktifkan Promo Diskon 15%" if is_id else "Activate 15% Promo Discount",
            description=(
                f"Terapkan diskon promo 15% untuk {p_name}"
                if is_id
                else f"Apply 15% promo discount for {p_name}"
            ),
            payload={
                "productId": str(top.get("product_id")),
                "productName": p_name,
                "discountPercent": 15,
                "reason": "AI Copilot slow-moving item promo",
            },
        )
        return answer, chart, action

    if topic == "top_menu":
        top = rows[0]
        p_name = str(top.get("product_name_snapshot") or top.get("product_name") or "-")
        gross_profit = int(top.get("gross_profit", 0))
        qty_sold = int(top.get("qty_sold", 0))
        total_revenue = int(top.get("total_revenue", 0))
        answer = (
            f"Menu dengan gross profit tertinggi 30 hari terakhir adalah **{p_name}** "
            f"dengan laba kotor **{_idr(gross_profit)}** "
            f"({qty_sold} pcs terjual, omzet {_idr(total_revenue)})."
            if is_id
            else f"Top menu item by gross profit in the last 30 days is **{p_name}** "
            f"with **{_idr(gross_profit)}** gross profit "
            f"({qty_sold} pcs sold, revenue {_idr(total_revenue)})."
        )
        chart = ChartPayload(
            type="bar",
            title="Top 5 Menu (Gross Profit)" if is_id else "Top 5 Menu Items (Gross Profit)",
            labels=[
                str(r.get("product_name_snapshot") or r.get("product_name") or "-")
                for r in rows
            ],
            series=[
                ChartSeries(
                    name="Laba Kotor (IDR)" if is_id else "Gross Profit (IDR)",
                    data=[int(r.get("gross_profit", 0)) for r in rows],
                ),
                ChartSeries(
                    name="Omzet (IDR)" if is_id else "Revenue (IDR)",
                    data=[int(r.get("total_revenue", 0)) for r in rows],
                ),
            ],
        )
        return answer, chart, None

    if topic == "shift_variance":
        top = rows[0]
        answer = (
            f"Menampilkan {len(rows)} riwayat tutup shift terakhir. "
            f"Terbaru di **{top.get('branch_name')}** ({top.get('shift_date')}): "
            f"selisih kas **{_idr(top.get('variance', 0))}**."
            if is_id
            else f"Showing the last {len(rows)} closed shifts. "
            f"Latest at **{top.get('branch_name')}** ({top.get('shift_date')}): "
            f"cash variance **{_idr(top.get('variance', 0))}**."
        )
        chart = ChartPayload(
            type="bar",
            title="Selisih Kas Shift" if is_id else "Shift Cash Variance",
            labels=[f"{r.get('branch_name')} ({r.get('shift_date')})" for r in rows],
            series=[
                ChartSeries(
                    name="Variance (IDR)",
                    data=[int(r.get("variance", 0)) for r in rows],
                )
            ],
        )
        return answer, chart, None

    # branch_revenue
    orders_word = "transaksi" if is_id else "orders"
    lines = "\n".join(
        f"- **{r.get('branch_name')}**: {_idr(r.get('total_revenue', 0))} "
        f"({int(r.get('total_orders', 0))} {orders_word})"
        for r in rows
    )
    answer = f"{'Omzet 7 hari terakhir' if is_id else 'Revenue, last 7 days'}:\n{lines}"
    chart = ChartPayload(
        type="bar",
        title="Omzet 7 Hari per Cabang" if is_id else "7-Day Revenue by Branch",
        labels=[str(r.get("branch_name", "-")) for r in rows],
        series=[
            ChartSeries(
                name="Omzet (IDR)" if is_id else "Revenue (IDR)",
                data=[int(r.get("total_revenue", 0)) for r in rows],
            ),
            ChartSeries(
                name="Net Sales (IDR)",
                data=[int(r.get("net_sales", 0)) for r in rows],
            ),
        ],
    )
    return answer, chart, None
