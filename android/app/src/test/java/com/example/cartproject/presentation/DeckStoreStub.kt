package com.example.cartproject.presentation

import com.example.cartproject.domain.Outcome
import com.example.cartproject.domain.decks.CatalogDeckContent
import com.example.cartproject.domain.decks.CatalogDeckId
import com.example.cartproject.domain.decks.CatalogDeckSummary
import com.example.cartproject.domain.decks.CatalogReader
import com.example.cartproject.domain.decks.Deck
import com.example.cartproject.domain.decks.DeckText
import com.example.cartproject.domain.decks.LocalCardId
import com.example.cartproject.domain.decks.LocalDeckContent
import com.example.cartproject.domain.decks.LocalDeckId
import com.example.cartproject.domain.decks.LocalDeckStore
import com.example.cartproject.domain.decks.OwnCardWrite
import java.time.Instant
import kotlinx.coroutines.flow.Flow

internal open class DeckStoreStub : LocalDeckStore {
    override fun observeDecks(): Flow<Outcome<List<Deck>>> = error("Unexpected list read")

    override suspend fun readDeck(id: LocalDeckId): Outcome<LocalDeckContent> =
        error("Unexpected deck read")

    override suspend fun saveOwnDeck(id: LocalDeckId?, text: DeckText): Outcome<LocalDeckId> =
        error("Unexpected deck save")

    override suspend fun saveOwnCard(write: OwnCardWrite): Outcome<LocalCardId> =
        error("Unexpected card save")

    override suspend fun findDownloadedDeck(sourceId: CatalogDeckId): Outcome<LocalDeckId?> =
        error("Unexpected download lookup")

    override suspend fun saveDownloadedDeck(
        content: CatalogDeckContent,
        receivedAt: Instant,
    ): Outcome<LocalDeckId> = error("Unexpected download save")

    override suspend fun deleteOwnDeck(id: LocalDeckId): Outcome<Unit> =
        error("Unexpected deck deletion")

    override suspend fun deleteOwnCard(deckId: LocalDeckId, cardId: LocalCardId): Outcome<Unit> =
        error("Unexpected card deletion")

    override suspend fun removeDownloadedDeck(id: LocalDeckId): Outcome<Unit> =
        error("Unexpected download removal")
}

internal open class CatalogReaderStub : CatalogReader {
    override suspend fun search(query: String): Outcome<List<CatalogDeckSummary>> =
        error("Unexpected catalog search")

    override suspend fun readDeck(id: CatalogDeckId): Outcome<CatalogDeckContent> =
        error("Unexpected catalog read")
}
