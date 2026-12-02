package com.example.cartproject.presentation.decks

import androidx.lifecycle.viewModelScope
import com.example.cartproject.domain.AppError
import com.example.cartproject.domain.Outcome
import com.example.cartproject.domain.decks.Card
import com.example.cartproject.domain.decks.CatalogCard
import com.example.cartproject.domain.decks.CatalogCardId
import com.example.cartproject.domain.decks.CatalogDeckContent
import com.example.cartproject.domain.decks.CatalogDeckId
import com.example.cartproject.domain.decks.CatalogReader
import com.example.cartproject.domain.decks.Deck
import com.example.cartproject.domain.decks.DeckOrigin
import com.example.cartproject.domain.decks.DownloadDeck
import com.example.cartproject.domain.decks.LocalCardId
import com.example.cartproject.domain.decks.LocalDeckContent
import com.example.cartproject.domain.decks.LocalDeckId
import com.example.cartproject.domain.decks.LocalDeckStore
import com.example.cartproject.domain.decks.ReadDeck
import com.example.cartproject.domain.decks.RemoveDownloadedDeck
import com.example.cartproject.presentation.CatalogReaderStub
import com.example.cartproject.presentation.DeckStoreStub
import com.example.cartproject.presentation.MainDispatcherRule
import com.example.cartproject.presentation.components.DeckCardOrigin
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule

@OptIn(ExperimentalCoroutinesApi::class)
class DeckDetailViewModelTest {
    @get:Rule
    val mainDispatcher: TestRule = MainDispatcherRule()

    private val catalogId = CatalogDeckId(UUID(0, 1))
    private val deckId = LocalDeckId(7)
    private val now = Instant.parse("2026-12-01T10:00:00Z")

    @Test
    fun catalogPreviewRetriesReadingAndSavingWithoutDuplicateDownloads() = runTest {
        val card = CatalogCard(CatalogCardId(UUID(0, 2)), "Столица Италии?", "Рим")
        val content = CatalogDeckContent(catalogId, "География", "Столицы", listOf(card))
        val catalog = object : CatalogReaderStub() {
            var result: Outcome<CatalogDeckContent> = Outcome.Failure(AppError.Network)

            override suspend fun readDeck(id: CatalogDeckId): Outcome<CatalogDeckContent> {
                assertEquals(catalogId, id)
                return result
            }
        }
        val store = object : DeckStoreStub() {
            var saves = 0

            override suspend fun findDownloadedDeck(
                sourceId: CatalogDeckId,
            ): Outcome<LocalDeckId?> {
                assertEquals(catalogId, sourceId)
                return Outcome.Success(null)
            }

            override suspend fun saveDownloadedDeck(
                content: CatalogDeckContent,
                receivedAt: Instant,
            ): Outcome<LocalDeckId> {
                assertEquals(listOf(card), content.cards)
                assertEquals(now, receivedAt)
                saves++
                return if (saves ==
                    1
                ) {
                    Outcome.Failure(AppError.LocalWrite)
                } else {
                    Outcome.Success(deckId)
                }
            }
        }
        val model = model(DeckSource.Catalog(catalogId), store, catalog)

        try {
            assertNull(model.uiState.value.result)
            runCurrent()
            assertEquals(Outcome.Failure(AppError.Network), model.uiState.value.result)
            model.download()
            assertEquals(DeckDetailAction.Idle, model.uiState.value.action)

            catalog.result = Outcome.Success(content)
            model.retryRead()
            runCurrent()
            val preview = Outcome.Success(
                DeckDetails(
                    content.title,
                    content.description,
                    DeckCardOrigin.Catalog,
                    listOf(DeckDetailCard(card.id.value.toString(), card.question, card.answer)),
                ),
            )
            assertEquals(preview, model.uiState.value.result)

            model.download()
            assertEquals(DeckDetailAction.Downloading, model.uiState.value.action)
            model.download()
            runCurrent()
            assertEquals(1, store.saves)
            assertEquals(DeckDetailAction.Failed(AppError.LocalWrite), model.uiState.value.action)
            assertEquals(preview, model.uiState.value.result)

            model.download()
            runCurrent()
            assertEquals(DeckDetailAction.Downloaded(deckId), model.uiState.value.action)
            assertEquals(deckId, model.uiState.value.savedCopy)
            model.download()
            runCurrent()
            assertEquals(2, store.saves)
        } finally {
            model.viewModelScope.cancel()
        }
    }

    @Test
    fun refreshingAnOwnedDeckShowsEditsAndKeepsRemovalUnavailable() = runTest {
        val card = Card(LocalCardId(10), deckId, "Вопрос", "Ответ")
        val store = object : DeckStoreStub() {
            var content = LocalDeckContent(Deck(deckId, "Набор", ""), emptyList())

            override suspend fun readDeck(id: LocalDeckId): Outcome<LocalDeckContent> {
                assertEquals(deckId, id)
                return Outcome.Success(content)
            }
        }
        val model = model(DeckSource.Local(deckId), store)

        try {
            runCurrent()
            model.removeSavedCopy()
            assertEquals(DeckDetailAction.Idle, model.uiState.value.action)

            val edited = store.content.deck.copy(
                title = "После правки",
                description = "Новые карточки",
            )
            store.content = LocalDeckContent(edited, listOf(card))
            model.refreshLocal()
            runCurrent()
            assertEquals(
                Outcome.Success(
                    DeckDetails(
                        edited.title,
                        edited.description,
                        DeckCardOrigin.Owned,
                        listOf(DeckDetailCard("10", card.question, card.answer)),
                    ),
                ),
                model.uiState.value.result,
            )
        } finally {
            model.viewModelScope.cancel()
        }
    }

    @Test
    fun downloadedDeckCanRetryRemovalAfterWriteFailure() = runTest {
        val deck = Deck(deckId, "География", "", DeckOrigin.Downloaded(catalogId))
        val store = object : DeckStoreStub() {
            var removals = 0

            override suspend fun readDeck(id: LocalDeckId): Outcome<LocalDeckContent> =
                Outcome.Success(LocalDeckContent(deck, emptyList()))

            override suspend fun removeDownloadedDeck(id: LocalDeckId): Outcome<Unit> {
                assertEquals(deckId, id)
                removals++
                return if (removals ==
                    1
                ) {
                    Outcome.Failure(AppError.LocalWrite)
                } else {
                    Outcome.Success(Unit)
                }
            }
        }
        val model = model(DeckSource.Local(deckId), store)

        try {
            runCurrent()
            val preview = Outcome.Success(
                DeckDetails(deck.title, deck.description, DeckCardOrigin.Downloaded, emptyList()),
            )
            assertEquals(preview, model.uiState.value.result)

            model.removeSavedCopy()
            assertEquals(DeckDetailAction.Removing, model.uiState.value.action)
            model.removeSavedCopy()
            runCurrent()
            assertEquals(1, store.removals)
            assertEquals(DeckDetailAction.Failed(AppError.LocalWrite), model.uiState.value.action)
            assertEquals(preview, model.uiState.value.result)

            model.removeSavedCopy()
            runCurrent()
            assertEquals(DeckDetailAction.Removed, model.uiState.value.action)
            assertEquals(2, store.removals)
        } finally {
            model.viewModelScope.cancel()
        }
    }

    private fun model(
        source: DeckSource,
        store: LocalDeckStore,
        catalog: CatalogReader = CatalogReaderStub(),
    ) = DeckDetailViewModel(
        source,
        ReadDeck(store, catalog),
        DownloadDeck(catalog, store) { now },
        RemoveDownloadedDeck(store),
    )
}
