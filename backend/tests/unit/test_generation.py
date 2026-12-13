import asyncio
import json

import httpx2
import pytest
from fastapi.testclient import TestClient

from catalog.errors import CatalogError
from catalog.generation import GenerationLimit, GenerationResult, OvhCardGenerator
from catalog.main import create_app

NOTE = "Вода замерзает при 0 °C и кипит при 100 °C при нормальном давлении."


def call_model(handler):
    async def generate():
        transport = httpx2.MockTransport(handler)
        async with httpx2.AsyncClient(transport=transport) as client:
            return await OvhCardGenerator(client).generate(NOTE)

    return asyncio.run(generate())


def test_uses_anonymous_ovh_model_and_deduplicates_trimmed_cards():
    def handle(request):
        payload = json.loads(request.content)
        assert str(request.url) == "https://oai.endpoints.kepler.ai.cloud.ovh.net/v1/chat/completions"
        assert "Authorization" not in request.headers
        assert "provider" not in payload
        assert payload["model"] == "Qwen3.8-27B"
        assert payload["messages"][-1] == {"role": "user", "content": NOTE}
        assert payload["response_format"] == {"type": "json_object"}
        content = json.dumps({
            "cards": [
                {"question": " Когда вода замерзает? ", "answer": " 0 °C "},
                {"question": "когда вода замерзает?", "answer": "0 °C"},
            ],
        })
        return httpx2.Response(200, json={"choices": [{"message": {"content": content}}]})

    assert call_model(handle).model_dump() == {
        "cards": [{"question": "Когда вода замерзает?", "answer": "0 °C"}],
    }


@pytest.mark.parametrize(("status", "code"), [(429, "generation_busy"), (401, "generation_unavailable")])
def test_upstream_errors_are_safe(status, code):
    with pytest.raises(CatalogError) as failed:
        call_model(lambda request: httpx2.Response(status, json={"internal": "private provider detail"}))
    assert failed.value.code == code
    assert "private" not in str(failed.value)


def test_uses_another_ovh_model_when_the_primary_model_is_rate_limited():
    models = []

    def handle(request):
        payload = json.loads(request.content)
        models.append(payload["model"])
        assert payload["messages"][-1] == {"role": "user", "content": NOTE}
        assert payload["response_format"] == {"type": "json_object"}
        if payload["model"] == "Qwen3.8-27B":
            return httpx2.Response(429)
        content = json.dumps({"cards": [{"question": "Когда вода замерзает?", "answer": "0 °C"}]})
        return httpx2.Response(200, json={"choices": [{"message": {"content": content}}]})

    assert call_model(handle).model_dump() == {
        "cards": [{"question": "Когда вода замерзает?", "answer": "0 °C"}],
    }
    assert models == ["Qwen3.8-27B", "gpt-oss-20b"]


def test_invalid_model_payload_is_rejected():
    with pytest.raises(CatalogError) as failed:
        call_model(lambda request: httpx2.Response(200, json={"choices": [{"message": {"content": "{}"}}]}))
    assert failed.value.code == "generation_invalid"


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


def test_route_validates_text_and_generates_without_api_key(monkeypatch):
    async def generate(self, text):
        assert text == NOTE
        return GenerationResult.model_validate({"cards": [{"question": "Когда вода замерзает?", "answer": "0 °C"}]})

    monkeypatch.setattr(OvhCardGenerator, "generate", generate)
    monkeypatch.setenv("DATABASE_URL", "postgresql+psycopg://test@localhost/test")
    with TestClient(create_app()) as client:
        route = "/api/v1/flashcards/generate"
        invalid = client.post(route, json={"text": "коротко"})
        assert invalid.status_code == 422
        generated = client.post(route, json={"text": f" {NOTE} "})
        assert generated.status_code == 200
        assert generated.json() == {"cards": [{"question": "Когда вода замерзает?", "answer": "0 °C"}]}
        assert client.post(route, json={"text": NOTE}).status_code == 200
        assert client.post(route, json={"text": NOTE}).status_code == 429
