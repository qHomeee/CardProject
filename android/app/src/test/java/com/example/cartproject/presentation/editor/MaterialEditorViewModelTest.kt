package com.example.cartproject.presentation.editor

import androidx.lifecycle.viewModelScope
import com.example.cartproject.domain.AppError
import com.example.cartproject.domain.Outcome
import com.example.cartproject.domain.decks.Card
import com.example.cartproject.domain.decks.CardText
import com.example.cartproject.domain.decks.CatalogDeckId
import com.example.cartproject.domain.decks.Deck
import com.example.cartproject.domain.decks.DeckOrigin
import com.example.cartproject.domain.decks.DeckText
import com.example.cartproject.domain.decks.DeleteOwnMaterial
import com.example.cartproject.domain.decks.LocalCardId
import com.example.cartproject.domain.decks.LocalDeckContent
import com.example.cartproject.domain.decks.LocalDeckId
import com.example.cartproject.domain.decks.LocalDeckStore
import com.example.cartproject.domain.decks.MaterialField
import com.example.cartproject.domain.decks.MaterialIssue
import com.example.cartproject.domain.decks.OwnCardWrite
import com.example.cartproject.domain.decks.ReadDeck
import com.example.cartproject.domain.decks.SaveOwnCard
import com.example.cartproject.domain.decks.SaveOwnDeck
import com.example.cartproject.presentation.CatalogReaderStub
import com.example.cartproject.presentation.DeckStoreStub
import com.example.cartproject.presentation.MainDispatcherRule
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule

@OptIn(ExperimentalCoroutinesApi::class)
class MaterialEditorViewModelTest {
    @get:Rule
    val mainDispatcher: TestRule = MainDispatcherRule()

    private val deckId = LocalDeckId(4)
    private val cardId = LocalCardId(5)
    private val deck = Deck(deckId, "История", "События")
    private val now = Instant.parse("2026-12-01T10:00:00Z")

    @Test
    fun newDeckKeepsDraftOnValidationAndWriteFailure() = runTest {
        val store = object : DeckStoreStub() {
            val writes = mutableListOf<DeckText>()

            override suspend fun saveOwnDeck(
                id: LocalDeckId?,
                text: DeckText,
            ): Outcome<LocalDeckId> {
                assertNull(id)
                writes += text
                return if (writes.size ==
                    1
                ) {
                    Outcome.Failure(AppError.LocalWrite)
                } else {
                    Outcome.Success(deckId)
                }
            }
        }
        val model = model(EditorTarget.Deck(null), store)

        try {
            model.updatePrimary("  ")
            model.updateSecondary("События")
            model.save()
            runCurrent()
            assertEquals(
                mapOf(MaterialField.Title to MaterialIssue.Required),
                model.form.invalidFields,
            )
            assertEquals("События", model.form.secondaryText)
            assertTrue(store.writes.isEmpty())

            model.updatePrimary("История")
            assertTrue(model.form.invalidFields.isEmpty())
            model.save()
            assertEquals(EditorOperation.Save, model.form.operation)
            assertFalse(model.form.editable)
            model.updatePrimary("Случайная правка")
            model.save()
            runCurrent()
            assertEquals(EditorOperation.Save, model.form.failedOperation)
            assertEquals("История", model.form.primaryText)
            assertEquals("События", model.form.secondaryText)
            assertEquals(listOf(DeckText("История", "События")), store.writes)

            model.save()
            runCurrent()
            assertEquals(EditorCompletion.DeckSaved(deckId), model.form.completion)
            assertNull(model.form.failedOperation)
            assertEquals(List(2) { DeckText("История", "События") }, store.writes)
        } finally {
            model.viewModelScope.cancel()
        }
    }

    @Test
    fun newCardSavesNormalizedFieldsForTheSelectedDeck() = runTest {
        val store = object : DeckStoreStub() {
            val writes = mutableListOf<OwnCardWrite>()

            override suspend fun readDeck(id: LocalDeckId): Outcome<LocalDeckContent> {
                assertEquals(deckId, id)
                return Outcome.Success(LocalDeckContent(deck, emptyList()))
            }

            override suspend fun saveOwnCard(write: OwnCardWrite): Outcome<LocalCardId> {
                writes += write
                return Outcome.Success(cardId)
            }
        }
        val model = model(EditorTarget.Card(deckId, null), store)

        try {
            assertEquals(EditorUiState.Loading, model.uiState.value)
            runCurrent()
            assertEquals(EditorUiState.Form(), model.form)
            model.save()
            runCurrent()
            assertEquals(
                mapOf(
                    MaterialField.Question to MaterialIssue.Required,
                    MaterialField.Answer to MaterialIssue.Required,
                ),
                model.form.invalidFields,
            )
            assertTrue(store.writes.isEmpty())

            model.updatePrimary("  Вопрос?  ")
            assertEquals(
                mapOf(MaterialField.Answer to MaterialIssue.Required),
                model.form.invalidFields,
            )
            model.updateSecondary("  Ответ  ")
            model.save()
            runCurrent()
            assertEquals(EditorCompletion.CardSaved, model.form.completion)
            assertEquals(
                listOf(OwnCardWrite(deckId, null, CardText("Вопрос?", "Ответ"), now)),
                store.writes,
            )
        } finally {
            model.viewModelScope.cancel()
        }
    }

    @Test
    fun refreshingCardsAfterAnErrorPreservesTheDeckDraft() = runTest {
        val initialCard = Card(cardId, deckId, "Вопрос", "Ответ")
        val store = object : DeckStoreStub() {
            var result: Outcome<LocalDeckContent> =
                Outcome.Success(LocalDeckContent(deck, listOf(initialCard)))

            override suspend fun readDeck(id: LocalDeckId): Outcome<LocalDeckContent> = result
        }
        val model = model(EditorTarget.Deck(deckId), store)

        try {
            runCurrent()
            assertEquals(
                EditorUiState.Form(deck.title, deck.description, listOf(initialCard)),
                model.form,
            )
            model.updatePrimary("Новый заголовок")
            model.updateSecondary("Черновик описания")
            store.result = Outcome.Failure(AppError.LocalRead)
            model.refreshCards()
            runCurrent()
            assertTrue(model.form.cardListError)
            assertEquals(listOf(initialCard), model.form.cards)

            val editedCard = initialCard.copy(answer = "Новый ответ")
            store.result = Outcome.Success(LocalDeckContent(deck, listOf(editedCard)))
            model.refreshCards()
            runCurrent()
            assertEquals(
                EditorUiState.Form("Новый заголовок", "Черновик описания", listOf(editedCard)),
                model.form,
            )
        } finally {
            model.viewModelScope.cancel()
        }
    }

    @Test
    fun existingCardCanRetryReadingAndDeletion() = runTest {
        val card = Card(cardId, deckId, "Вопрос", "Ответ")
        val store = object : DeckStoreStub() {
            var result: Outcome<LocalDeckContent> = Outcome.Failure(AppError.LocalRead)
            var deletions = 0

            override suspend fun readDeck(id: LocalDeckId): Outcome<LocalDeckContent> = result

            override suspend fun deleteOwnCard(
                deckId: LocalDeckId,
                cardId: LocalCardId,
            ): Outcome<Unit> {
                assertEquals(deck.id, deckId)
                assertEquals(card.id, cardId)
                deletions++
                return if (deletions ==
                    1
                ) {
                    Outcome.Failure(AppError.LocalWrite)
                } else {
                    Outcome.Success(Unit)
                }
            }
        }
        val model = model(EditorTarget.Card(deckId, cardId), store)

        try {
            runCurrent()
            assertEquals(EditorUiState.ReadError(AppError.LocalRead), model.uiState.value)
            store.result = Outcome.Success(LocalDeckContent(deck, listOf(card)))
            model.retryRead()
            runCurrent()
            assertEquals(EditorUiState.Form(card.question, card.answer), model.form)

            model.delete()
            assertEquals(EditorOperation.Delete, model.form.operation)
            model.delete()
            runCurrent()
            assertEquals(1, store.deletions)
            assertEquals(
                EditorUiState.Form(
                    card.question,
                    card.answer,
                    failedOperation = EditorOperation.Delete,
                ),
                model.form,
            )

            model.delete()
            runCurrent()
            assertEquals(EditorCompletion.Deleted, model.form.completion)
            assertEquals(2, store.deletions)
        } finally {
            model.viewModelScope.cancel()
        }
    }

    @Test
    fun downloadedDeckDoesNotOpenForEditing() = runTest {
        val snapshot = deck.copy(origin = DeckOrigin.Downloaded(CatalogDeckId(UUID(0, 1))))
        val store = object : DeckStoreStub() {
            override suspend fun readDeck(id: LocalDeckId): Outcome<LocalDeckContent> =
                Outcome.Success(LocalDeckContent(snapshot, emptyList()))
        }
        val model = model(EditorTarget.Deck(deckId), store)

        try {
            runCurrent()
            model.updatePrimary("Новая версия")
            model.save()
            model.delete()
            runCurrent()
            assertEquals(EditorUiState.ReadError(AppError.ReadOnlyDeck), model.uiState.value)
        } finally {
            model.viewModelScope.cancel()
        }
    }

    private fun model(target: EditorTarget, store: LocalDeckStore) = MaterialEditorViewModel(
        target,
        ReadDeck(store, CatalogReaderStub()),
        SaveOwnDeck(store),
        SaveOwnCard(store) { now },
        DeleteOwnMaterial(store),
    )

    private val MaterialEditorViewModel.form: EditorUiState.Form
        get() = uiState.value as EditorUiState.Form
}
