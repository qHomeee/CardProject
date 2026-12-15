import asyncio
import json
from uuid import UUID

import httpx2
import pytest
from fastapi.testclient import TestClient

from catalog.errors import CatalogError
from catalog.generation import CHAT_URL, OAUTH_URL, GenerationLimit, GenerationResult, GigaChatCardGenerator
from catalog.main import create_app

NOTE = "Вода замерзает при 0 °C и кипит при 100 °C при нормальном давлении."


def call_model(handler, *, text=NOTE, mode="notes"):
    async def generate():
        def dispatch(request):
            if str(request.url) == OAUTH_URL:
                return httpx2.Response(200, json={"access_token": "access"})
            return handler(request)

        transport = httpx2.MockTransport(dispatch)
        async with httpx2.AsyncClient(transport=transport) as client:
            generator = GigaChatCardGenerator(client, "test-credentials")
            return (await generator.generate(text, mode)).model_dump()

    return asyncio.run(generate())


def test_sends_bearer_token_and_deduplicates_trimmed_cards():
    def handle(request):
        payload = json.loads(request.content)
        assert str(request.url) == CHAT_URL
        assert request.headers["Authorization"] == "Bearer access"
        assert payload["model"] == "GigaChat-2"
        assert payload["messages"][-1] == {"role": "user", "content": NOTE}
        content = json.dumps({
            "cards": [
                {"question": " Когда вода замерзает? ", "answer": " 0 °C "},
                {"question": "когда вода замерзает?", "answer": "0 °C"},
            ],
        })
        return httpx2.Response(200, json={"choices": [{"message": {"content": content}}]})

    assert call_model(handle) == {
        "cards": [{"question": "Когда вода замерзает?", "answer": "0 °C"}],
    }


@pytest.mark.parametrize(("status", "code"), [(429, "generation_busy"), (401, "generation_unavailable")])
def test_upstream_errors_are_safe(status, code):
    with pytest.raises(CatalogError) as failed:
        call_model(lambda request: httpx2.Response(status, json={"internal": "private provider detail"}))
    assert failed.value.code == code
    assert "private" not in str(failed.value)


def test_reuses_token_and_refreshes_once_when_gigachat_rejects_it():
    issued = []
    seen = []

    def handle(request):
        if str(request.url) == OAUTH_URL:
            assert request.headers["Authorization"] == "Basic test-credentials"
            assert UUID(request.headers["RqUID"]).version == 4
            assert request.content == b"scope=GIGACHAT_API_PERS"
            token = f"token-{len(issued) + 1}"
            issued.append(token)
            return httpx2.Response(200, json={"access_token": token})

        seen.append(request.headers["Authorization"])
        if len(seen) == 2:
            return httpx2.Response(401)
        content = 'Результат:\n```json\n{"cards":[]}\n```'
        return httpx2.Response(200, json={"choices": [{"message": {"content": content}}]})

    async def run():
        async with httpx2.AsyncClient(transport=httpx2.MockTransport(handle)) as client:
            generator = GigaChatCardGenerator(client, "test-credentials")
            assert (await generator.generate(NOTE)).cards == []
            assert (await generator.generate(NOTE)).cards == []

    asyncio.run(run())
    assert issued == ["token-1", "token-2"]
    assert seen == ["Bearer token-1", "Bearer token-1", "Bearer token-2"]


def test_invalid_model_payload_is_rejected():
    with pytest.raises(CatalogError) as failed:
        call_model(lambda request: httpx2.Response(200, json={"choices": [{"message": {"content": "{}"}}]}))
    assert failed.value.code == "generation_invalid"


def test_short_topic_asks_for_facts_on_the_topic():
    def handle(request):
        messages = json.loads(request.content)["messages"]
        assert messages[-1] == {"role": "user", "content": "Физика"}
        assert "по указанной теме" in messages[0]["content"]
        return httpx2.Response(200, json={"choices": [{"message": {"content": '{"cards":[]}'}}]})

    assert call_model(handle, text="Физика", mode="topic") == {"cards": []}


def test_model_quota_is_shared_and_expires(monkeypatch):
    now = 100.0
    monkeypatch.setattr("catalog.generation.monotonic", lambda: now)
    limit = GenerationLimit()
    limit.take()
    limit.take()
    with pytest.raises(CatalogError) as failed:
        limit.take()
    assert failed.value.status == 429
    now += 60
    limit.take()


def test_route_validates_text_and_uses_configured_generator(monkeypatch):
    async def generate(self, text, mode):
        assert (text, mode) in [(NOTE, "notes"), ("Физика", "topic")]
        return GenerationResult.model_validate({"cards": [{"question": "Когда вода замерзает?", "answer": "0 °C"}]})

    monkeypatch.setattr(GigaChatCardGenerator, "generate", generate)
    monkeypatch.setenv("DATABASE_URL", "postgresql+psycopg://test@localhost/test")
    monkeypatch.setenv("GIGACHAT_CREDENTIALS", "test-credentials")
    monkeypatch.delenv("GIGACHAT_CA_FILE", raising=False)
    with TestClient(create_app()) as client:
        route = "/api/v1/flashcards/generate"
        invalid = client.post(route, json={"text": "коротко"})
        assert invalid.status_code == 422
        assert client.post(route, json={"mode": "topic", "text": "я" * 161}).status_code == 422
        assert client.post(route, json={"mode": "notes", "text": "я" * 12001}).status_code == 422
        generated = client.post(route, json={"text": f" {NOTE} "})
        assert generated.status_code == 200
        assert generated.json() == {"cards": [{"question": "Когда вода замерзает?", "answer": "0 °C"}]}
        assert client.post(route, json={"mode": "topic", "text": " Физика "}).status_code == 200
        assert client.post(route, json={"text": NOTE}).status_code == 429


def test_route_stays_available_without_credentials(monkeypatch):
    monkeypatch.setenv("DATABASE_URL", "postgresql+psycopg://test@localhost/test")
    monkeypatch.delenv("GIGACHAT_CREDENTIALS", raising=False)
    with TestClient(create_app()) as client:
        response = client.post("/api/v1/flashcards/generate", json={"text": NOTE})
        assert response.status_code == 503
        assert response.json()["error"]["code"] == "generation_unavailable"
