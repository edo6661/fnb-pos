from functools import lru_cache

from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(
        env_file=".env",
        env_file_encoding="utf-8",
        extra="ignore",
    )

    ai_port: int = 8001
    ai_service_secret: str = "dev-ai-service-secret"
    ai_database_url: str = (
        "postgresql+psycopg://kopinusa_ai_ro:kopinusa_ai_ro_dev@localhost:5433/kopinusa_pos"
    )
    gemini_api_key: str = ""
    gemini_model: str = "gemini-3.5-flash-lite"
    ai_fake_llm: bool = True
    tz: str = "Asia/Jakarta"

    @property
    def sqlalchemy_database_url(self) -> str:
        url = self.ai_database_url.strip()
        if url.startswith("postgresql://"):
            return url.replace("postgresql://", "postgresql+psycopg://", 1)
        return url

    @property
    def use_fake_llm(self) -> bool:
        # fall back to deterministic fake llm if key is missing
        return self.ai_fake_llm or not self.gemini_api_key.strip()


@lru_cache
def get_settings() -> Settings:
    return Settings()
