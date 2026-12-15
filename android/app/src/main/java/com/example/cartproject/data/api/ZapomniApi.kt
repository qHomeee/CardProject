package com.example.cartproject.data.api

import com.example.cartproject.domain.decks.GenerationMode
import io.ktor.client.statement.HttpResponse
import java.util.UUID

/** HTTP-операции публичного API «Запомни». */
internal interface ZapomniApi {
    /** Запрашивает список наборов по поисковой строке. */
    suspend fun searchDecks(query: String): HttpResponse

    /** Запрашивает набор с карточками по идентификатору каталога. */
    suspend fun getDeck(id: UUID): HttpResponse

    /** Отправляет тему или конспект в FastAPI для подготовки черновиков. */
    suspend fun generateCardDrafts(text: String, mode: GenerationMode): HttpResponse
}
