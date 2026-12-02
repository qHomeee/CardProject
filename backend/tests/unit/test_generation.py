import asyncio
import json

import httpx2
import pytest
from fastapi.testclient import TestClient

from catalog.errors import CatalogError
from catalog.generation import GenerationLimit, OpenRouter
from catalog.main import create_app

NOTE = "Вода замерзает при 0 °C и кипит при 100 °C при нормальном давлении."


def call_model(handler):
    async def generate():
        transport = httpx2.MockTransport(handler)
        async with httpx2.AsyncClient(transport=transport) as client:
            return await OpenRouter(client).generate(NOTE)

    return asyncio.run(generate())


def test_uses_free_router_and_deduplicates_trimmed_cards():
    def handle(request):
        payload = json.loads(request.content)
        assert payload["model"] == "openrouter/free"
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


def test_invalid_model_payload_is_rejected():
    with pytest.raises(CatalogError) as failed:
        call_model(lambda request: httpx2.Response(200, json={"choices": [{"message": {"content": "{}"}}]}))
    assert failed.value.code == "generation_invalid"


def test_repeated_requests_hit_client_limit():
    limit = GenerationLimit()
    for _ in range(4):
        limit.take("student")
    with pytest.raises(CatalogError) as failed:
        limit.take("student")
    assert failed.value.status == 429
    limit.take("another_student")


def test_route_validates_text_and_handles_missing_configuration(monkeypatch):
    monkeypatch.delenv("OPENROUTER_API_KEY", raising=False)
    monkeypatch.setenv("DATABASE_URL", "postgresql+psycopg://test@localhost/test")
    with TestClient(create_app()) as client:
        route = "/api/v1/flashcards/generate"
        invalid = client.post(route, json={"text": "коротко"})
        assert invalid.status_code == 422
        missing_key = client.post(route, json={"text": NOTE})
        assert missing_key.status_code == 503
        assert missing_key.json()["error"]["code"] == "generation_unavailable"
