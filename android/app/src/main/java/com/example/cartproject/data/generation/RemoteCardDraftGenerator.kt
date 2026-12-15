package com.example.cartproject.data.generation

import com.example.cartproject.data.api.ZapomniApi
import com.example.cartproject.domain.AppError
import com.example.cartproject.domain.Outcome
import com.example.cartproject.domain.decks.CardDraftGenerator
import com.example.cartproject.domain.decks.CardText
import com.example.cartproject.domain.decks.GenerationMode
import com.example.cartproject.domain.decks.MAX_GENERATED_CARDS
import com.example.cartproject.domain.decks.MaterialValidator
import io.ktor.client.call.NoTransformationFoundException
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.ContentConvertException
import java.io.IOException
import java.net.SocketTimeoutException
import javax.inject.Inject
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.Serializable

/** Запрашивает черновики у FastAPI и проверяет формат ответа. */
internal class RemoteCardDraftGenerator @Inject constructor(private val api: ZapomniApi) :
    CardDraftGenerator {
    override suspend fun generate(text: String, mode: GenerationMode): Outcome<List<CardText>> =
        try {
            val response = api.generateCardDrafts(text, mode)
            when (response.status) {
                HttpStatusCode.OK -> response.body<GenerationResponse>().validatedCards()
                HttpStatusCode.TooManyRequests -> Outcome.Failure(AppError.Generation.Busy)
                HttpStatusCode.GatewayTimeout -> Outcome.Failure(AppError.Generation.Timeout)
                HttpStatusCode.BadGateway -> Outcome.Failure(AppError.Generation.InvalidResponse)
                else -> Outcome.Failure(AppError.Generation.Unavailable)
            }
        } catch (_: NoTransformationFoundException) {
            Outcome.Failure(AppError.Generation.InvalidResponse)
        } catch (_: ContentConvertException) {
            Outcome.Failure(AppError.Generation.InvalidResponse)
        } catch (failure: IOException) {
            currentCoroutineContext().ensureActive()
            val error = when (failure) {
                is HttpRequestTimeoutException,
                is SocketTimeoutException,
                -> AppError.Generation.Timeout
                else -> AppError.Network
            }
            Outcome.Failure(error)
        }
}

@Serializable
private data class GenerationResponse(val cards: List<GeneratedCard>)

@Serializable
private data class GeneratedCard(val question: String, val answer: String)

private fun GenerationResponse.validatedCards(): Outcome<List<CardText>> {
    val invalid = Outcome.Failure(AppError.Generation.InvalidResponse)
    if (cards.size > MAX_GENERATED_CARDS) return invalid
    val drafts = cards.map { card ->
        (MaterialValidator.card(card.question, card.answer) as? Outcome.Success)?.value
            ?: return invalid
    }
    return Outcome.Success(drafts)
}
