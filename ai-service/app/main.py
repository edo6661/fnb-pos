import hmac

from fastapi import Depends, FastAPI, Header, HTTPException, status

from app.config import get_settings
from app.graph import run_copilot
from app.schemas import ChatRequest, ChatResponse

app = FastAPI(title="KopiNusa AI Store Manager Copilot", version="0.1.0")


def verify_service_secret(x_ai_service_secret: str | None = Header(default=None)) -> None:
    expected = get_settings().ai_service_secret
    if not x_ai_service_secret or not hmac.compare_digest(x_ai_service_secret, expected):
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Invalid AI service secret",
        )


@app.get("/health")
def health() -> dict[str, str | bool]:
    settings = get_settings()
    return {
        "status": "UP",
        "service": "kopinusa-ai-service",
        "fakeLlm": settings.use_fake_llm,
    }


@app.post(
    "/copilot/chat",
    response_model=ChatResponse,
    dependencies=[Depends(verify_service_secret)],
)
def copilot_chat(payload: ChatRequest) -> ChatResponse:
    return run_copilot(
        prompt=payload.prompt,
        branch_id=payload.branch_id,
        language=payload.language,
        history=[item.model_dump() for item in payload.history],
    )
