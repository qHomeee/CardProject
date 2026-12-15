"""Генерация черновиков карточек через GigaChat."""

import asyncio
import re
from collections import deque
from time import monotonic
from typing import Annotated, Literal
from uuid import uuid4

import httpx2
from fastapi import APIRouter, Request
from pydantic import (
    BaseModel,
    BeforeValidator,
    ConfigDict,
    Field,
    StringConstraints,
    ValidationInfo,
    field_validator,
)

from catalog.errors import CatalogError
from catalog.schemas import CardWrite, normalize_text

MODEL = "GigaChat-2"
OAUTH_URL = "https://ngw.devices.sberbank.ru:9443/api/v2/oauth"
CHAT_URL = "https://api.giga.chat/v1/chat/completions"
TOKEN_LIFETIME = 29 * 60
MAX_CARDS = 5
JSON_BLOCK = re.compile(r"```(?:json)?[ \t]*\r?\n(.*?)```", re.IGNORECASE | re.DOTALL)

router = APIRouter(prefix="/api/v1", tags=["Карточки с ИИ"])
GenerationMode = Literal["topic", "notes"]


class GenerationRequest(BaseModel):
    """Короткая тема или текст конспекта для генерации."""

    model_config = ConfigDict(extra="forbid")
    mode: GenerationMode = "notes"
    text: Annotated[
        str, StringConstraints(strict=True, min_length=1, max_length=12000), BeforeValidator(normalize_text)
    ]

    @field_validator("text")
    @classmethod
    def validate_length(cls, text: str, info: ValidationInfo) -> str:
        """Проверяет длину текста по выбранному режиму."""
        mode = info.data.get("mode", "notes")
        if mode == "topic" and len(text) > 160:
            raise ValueError("Тема должна содержать от 1 до 160 символов.")
        if mode == "notes" and len(text) < 20:
            raise ValueError("Конспект должен содержать от 20 до 12000 символов.")
        return text


class GenerationResult(BaseModel):
    """Черновики, которые пользователь проверит перед сохранением."""

    model_config = ConfigDict(extra="forbid")
    cards: list[CardWrite] = Field(max_length=MAX_CARDS)


class GenerationLimit:
    """Ограничивает частоту запросов к генерации для всех клиентов FastAPI."""

    def __init__(self) -> None:
        self.recent: deque[float] = deque()

    def take(self) -> None:
        """Резервирует запрос или возвращает ошибку, пока квота занята."""
        now = monotonic()
        while self.recent and self.recent[0] <= now - 60:
            self.recent.popleft()
        if len(self.recent) >= 2:
            raise busy()
        self.recent.append(now)


def busy() -> CatalogError:
    return CatalogError(429, "generation_busy", "Слишком много запросов. Попробуйте позже.")


def unavailable() -> CatalogError:
    return CatalogError(503, "generation_unavailable", "Генерация временно недоступна.")


class GigaChatCardGenerator:
    """Авторизуется в GigaChat и проверяет полученные черновики."""

    def __init__(self, client: httpx2.AsyncClient, credentials: str):
        self.client = client
        self.credentials = credentials
        self.token: str | None = None
        self.token_expires = 0.0
        self.token_lock = asyncio.Lock()

    async def _access_token(self, rejected: str | None = None) -> str:
        async with self.token_lock:
            if self.token and self.token != rejected and monotonic() < self.token_expires:
                return self.token
            self.token = None
            response = await self.client.post(
                OAUTH_URL,
                headers={"Authorization": f"Basic {self.credentials}", "RqUID": str(uuid4())},
                data={"scope": "GIGACHAT_API_PERS"},
            )
            if response.status_code == 429:
                raise busy()
            if response.status_code != 200:
                raise unavailable()
            try:
                token = response.json()["access_token"]
                if not isinstance(token, str) or not token or any(char.isspace() for char in token):
                    raise ValueError("Invalid access token")
            except (ValueError, KeyError, TypeError):
                raise unavailable() from None
            self.token = token
            self.token_expires = monotonic() + TOKEN_LIFETIME
            return token

    async def generate(self, text: str, mode: GenerationMode = "notes") -> GenerationResult:
        """Генерирует до пяти вопросов по теме или на основе конспекта."""
        instructions = {
            "topic": "Подбери общеизвестные учебные факты по указанной теме.",
            "notes": "Используй только факты из конспекта, не дополняй его сведениями извне.",
        }
        payload = {
            "model": MODEL,
            "max_tokens": 1500,
            "temperature": 0.2,
            "stream": False,
            "messages": [
                {
                    "role": "system",
                    "content": (
                        f"Создай до пяти учебных карточек на языке исходного текста. {instructions[mode]} "
                        "Используй сообщение пользователя как исходный материал. "
                        "Верни только JSON без комментариев и Markdown. "
                        "Объект с ключом cards содержит массив объектов с ключами question и answer. "
                        "Сделай вопросы и ответы короткими, по одному факту на карточку. "
                        "Если нет материала для карточек, верни пустой массив cards."
                    ),
                },
                {"role": "user", "content": text},
            ],
        }
        try:
            async with asyncio.timeout(20):
                token = await self._access_token()
                response = await self.client.post(CHAT_URL, headers={"Authorization": f"Bearer {token}"}, json=payload)
                if response.status_code == 401:
                    token = await self._access_token(rejected=token)
                    response = await self.client.post(
                        CHAT_URL, headers={"Authorization": f"Bearer {token}"}, json=payload
                    )
        except (TimeoutError, httpx2.TimeoutException):
            raise CatalogError(504, "generation_timeout", "Модель не успела ответить.") from None
        except httpx2.HTTPError:
            raise unavailable() from None
        if response.status_code == 429:
            raise busy()
        if response.status_code != 200:
            raise unavailable()
        try:
            content = response.json()["choices"][0]["message"]["content"]
            if not isinstance(content, str):
                raise ValueError("Missing card content")
            blocks = JSON_BLOCK.findall(content)
            result = GenerationResult.model_validate_json(blocks[0] if len(blocks) == 1 else content)
        except (ValueError, KeyError, IndexError, TypeError):
            raise CatalogError(502, "generation_invalid", "Модель вернула неполный ответ.") from None
        unique: dict[str, CardWrite] = {}
        for card in result.cards:
            unique.setdefault(card.question.casefold(), card)
        return GenerationResult(cards=list(unique.values()))


@router.post("/flashcards/generate", response_model=GenerationResult)
async def generate_cards(body: GenerationRequest, request: Request) -> GenerationResult:
    """Принимает тему или конспект и выдаёт предложения для локального набора."""
    generator: GigaChatCardGenerator | None = request.app.state.generator
    if generator is None:
        raise unavailable()
    request.app.state.generation_limit.take()
    return await generator.generate(body.text, body.mode)
