package com.example.cartproject.data.local

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.cartproject.MainActivity
import com.example.cartproject.domain.Outcome
import com.example.cartproject.domain.decks.DeleteOwnMaterial
import com.example.cartproject.domain.decks.SaveOwnCard
import com.example.cartproject.domain.decks.SaveOwnDeck
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Проверяет связь экрана с настоящим Room и графом приложения. */
@RunWith(AndroidJUnit4::class)
@HiltAndroidTest
class SavedDeckActivityTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @Inject
    lateinit var save: SaveOwnDeck

    @Inject
    lateinit var delete: DeleteOwnMaterial

    @Inject
    lateinit var saveCard: SaveOwnCard

    @Before
    fun inject() {
        hilt.inject()
    }

    @get:Rule(order = 1)
    val rule = createAndroidComposeRule<MainActivity>()

    /** Экран видит запись Room и поднимает её после пересоздания Activity. */
    @Test
    fun displaysSavedDeckAfterActivityRecreation() {
        val title = "Офлайн набор ${UUID.randomUUID().toString().take(6)}"
        val id = runBlocking { (save(null, title, "Проверка Room") as Outcome.Success).value }
        try {
            val savedCard = runBlocking { saveCard(id, null, "Столица Португалии?", "Лиссабон") }
            assertTrue(savedCard is Outcome.Success)
            rule.onNode(hasText("Мои наборы") and isSelectable()).performClick()
            waitForTitle(title)
            rule.onNodeWithText(title).performClick()
            waitForTitle("Лиссабон")
            rule.activityRule.scenario.recreate()
            waitForTitle("Столица Португалии?")
            waitForTitle("Лиссабон")
            rule.onNodeWithContentDescription("Назад").performClick()
            waitForTitle(title)
        } finally {
            runBlocking { assertEquals(Outcome.Success(Unit), delete.deck(id)) }
        }
    }

    private fun waitForTitle(title: String) {
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithText(title).assertIsDisplayed()
    }
}
