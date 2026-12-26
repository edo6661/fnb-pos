from typing import Any, Literal
from uuid import UUID

from pydantic import BaseModel, Field


class ChatHistoryItem(BaseModel):
    role: Literal["user", "assistant"]
    content: str = Field(..., min_length=1, max_length=2000)


class ChatRequest(BaseModel):
    prompt: str = Field(..., min_length=1, max_length=1500)
    branch_id: str = Field(default="ALL", description="Branch UUID or 'ALL'")
    language: Literal["id", "en"] = "id"
    owner_user_id: UUID | None = None
    history: list[ChatHistoryItem] = Field(default_factory=list, max_length=10)


class ChartSeries(BaseModel):
    name: str
    data: list[float | int]


class ChartPayload(BaseModel):
    type: Literal["bar", "line"]
    title: str
    labels: list[str]
    series: list[ChartSeries]


class ActionCardPayload(BaseModel):
    actionKey: str
    type: Literal["DRAFT_RESTOCK", "PROMO_DISCOUNT"]
    label: str
    description: str
    payload: dict[str, Any]


class ChatResponse(BaseModel):
    answer: str
    trace: list[str]
    sql: str | None = None
    chart: ChartPayload | None = None
    action_card: ActionCardPayload | None = None
    fallback: bool = False
    # answered by the built-in assistant because the LLM provider failed
    backup: bool = False
