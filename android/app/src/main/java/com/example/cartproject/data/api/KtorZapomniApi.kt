package com.example.cartproject.data.api

import com.example.cartproject.domain.decks.GenerationMode
import io.ktor.client.HttpClient
import io.ktor.client.plugins.timeout
import io.ktor.client.request.accept
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.request.url
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.Url
import io.ktor.http.appendPathSegments
import io.ktor.http.contentType
import java.util.UUID
import javax.inject.Inject
import kotlinx.serialization.Serializable

/** Выполняет HTTP-запросы к FastAPI через общий Ktor-клиент. */
internal class KtorZapomniApi @Inject constructor(
    private val client: HttpClient,
    private val origin: Url,
) : ZapomniApi {
    override suspend fun searchDecks(query: String): HttpResponse = client.get(origin) {
        url {
            appendPathSegments("api", "v1", "decks")
            if (query.isNotEmpty()) parameters.append("q", query)
        }
        accept(ContentType.Application.Json)
    }

    override suspend fun getDeck(id: UUID): HttpResponse = client.get(origin) {
        url { appendPathSegments("api", "v1", "decks", id.toString()) }
        accept(ContentType.Application.Json)
    }

    override suspend fun generateCardDrafts(text: String, mode: GenerationMode): HttpResponse =
        client.post(origin) {
            url { appendPathSegments("api", "v1", "flashcards", "generate") }
            timeout {
                requestTimeoutMillis = 26_000
                socketTimeoutMillis = 25_000
            }
            contentType(ContentType.Application.Json)
            setBody(GenerationRequest(text, mode.name.lowercase()))
        }
}

@Serializable
private data class GenerationRequest(val text: String, val mode: String)
