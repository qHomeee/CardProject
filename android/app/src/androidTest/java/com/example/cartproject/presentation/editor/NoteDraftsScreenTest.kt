package com.example.cartproject.presentation.editor

import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso.closeSoftKeyboard
import com.example.cartproject.data.local.RoomLocalDeckStore
import com.example.cartproject.data.local.ZapomniDatabase
import com.example.cartproject.domain.AppError
import com.example.cartproject.domain.Outcome
import com.example.cartproject.domain.decks.CardDraftGenerator
import com.example.cartproject.domain.decks.CardText
import com.example.cartproject.domain.decks.DeckText
import com.example.cartproject.domain.decks.GenerationMode
import com.example.cartproject.domain.decks.SaveOwnCard
import com.example.cartproject.presentation.theme.ZapomniTheme
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class NoteDraftsScreenTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun retriesGenerationAndSavesOnlyTheEditedDraft() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(context, ZapomniDatabase::class.java).build()
        val store = RoomLocalDeckStore(database)
        val note = "Вода замерзает при 0 градусах Цельсия."
        val deck = runBlocking {
            (store.saveOwnDeck(null, DeckText("Физика", "")) as Outcome.Success).value
        }
        var requests = 0
        val generator = CardDraftGenerator { text, mode ->
            assertEquals(note, text)
            assertEquals(GenerationMode.Notes, mode)
            requests++
            if (requests == 1) {
                Outcome.Failure(AppError.Network)
            } else {
                Outcome.Success(listOf(CardText("Когда вода замерзает?", "Ноль")))
            }
        }
        val model = rule.runOnUiThread { NoteDraftsViewModel(deck, generator, SaveOwnCard(store)) }
        try {
            rule.setContent {
                ZapomniTheme { NoteDraftsScreen(model, model.uiState.collectAsState().value) {} }
            }
            tap("По конспекту")
            val noteField = rule.onNodeWithContentDescription("Конспект")
            noteField.performTextReplacement(note)
            closeSoftKeyboard()
            tap("Предложить карточки")
            expect("Проверьте интернет и повторите запрос")
            noteField.assertTextContains(note)

            tap("Предложить карточки")
            expect("Черновик 1")
            rule.onNodeWithContentDescription("Ответ").performTextReplacement("0 °C")
            closeSoftKeyboard()
            tap("Сохранить карточку")
            expect("Карточка сохранена")

            val saved =
                runBlocking { (store.readDeck(deck) as Outcome.Success).value.cards.single() }
            assertEquals("Когда вода замерзает?", saved.question)
            assertEquals("0 °C", saved.answer)
            rule.runOnIdle { assertEquals(2, requests) }
        } finally {
            model.viewModelScope.cancel()
            database.close()
        }
    }

    private fun tap(text: String) {
        expect(text)
        rule.onNodeWithText(text).performClick()
    }

    private fun expect(text: String) {
        rule.waitUntil(5_000) { rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText(text).assertIsDisplayed()
    }
}
