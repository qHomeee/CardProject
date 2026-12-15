package com.example.cartproject.data.generation

import com.example.cartproject.data.api.KtorZapomniApi
import com.example.cartproject.data.api.configureZapomniHttp
import com.example.cartproject.domain.AppError
import com.example.cartproject.domain.Outcome
import com.example.cartproject.domain.decks.CardText
import com.example.cartproject.domain.decks.GenerationMode
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import io.ktor.http.content.OutgoingContent
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RemoteCardDraftGeneratorTest {
    private val origin = Url("https://catalog.example")
    private val note = "Вода замерзает при 0 градусах Цельсия."
    private val jsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")

    @Test
    fun sendsNoteToTheCatalogServerAndValidatesGeneratedCards() = runTest {
        val engine = MockEngine { request ->
            assertEquals(HttpMethod.Post, request.method)
            assertEquals(
                "https://catalog.example/api/v1/flashcards/generate",
                request.url.toString(),
            )
            assertNull(request.headers[HttpHeaders.Authorization])
            val body = (request.body as OutgoingContent.ByteArrayContent).bytes().decodeToString()
            assertEquals(
                note,
                Json.parseToJsonElement(body).jsonObject["text"]?.jsonPrimitive?.content,
            )
            assertEquals(
                "notes",
                Json.parseToJsonElement(body).jsonObject["mode"]?.jsonPrimitive?.content,
            )
            respond(
                """{"cards":[{"question":" Когда замерзает вода? ","answer":" 0 °C "}]}""",
                headers = jsonHeaders,
            )
        }
        HttpClient(engine) { configureZapomniHttp() }.use { client ->
            assertEquals(
                Outcome.Success(listOf(CardText("Когда замерзает вода?", "0 °C"))),
                RemoteCardDraftGenerator(
                    KtorZapomniApi(client, origin),
                ).generate(note, GenerationMode.Notes),
            )
        }
    }

    @Test
    fun handlesRateLimitAndRejectsAnInvalidDraft() = runTest {
        val cases = listOf(
            Triple(HttpStatusCode.TooManyRequests, "{}", AppError.Generation.Busy),
            Triple(
                HttpStatusCode.OK,
                """{"cards":[{"question":"","answer":"0"}]}""",
                AppError.Generation.InvalidResponse,
            ),
        )
        for ((status, body, error) in cases) {
            val engine = MockEngine { respond(body, status, jsonHeaders) }
            HttpClient(engine) { configureZapomniHttp() }.use { client ->
                assertEquals(
                    Outcome.Failure(error),
                    RemoteCardDraftGenerator(
                        KtorZapomniApi(client, origin),
                    ).generate(note, GenerationMode.Notes),
                )
            }
        }
    }
}
