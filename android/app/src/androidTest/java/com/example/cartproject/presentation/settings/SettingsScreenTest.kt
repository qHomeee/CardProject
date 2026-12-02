package com.example.cartproject.presentation.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.cartproject.JourneySettingsStore
import com.example.cartproject.domain.AppError
import com.example.cartproject.domain.Outcome
import com.example.cartproject.domain.settings.ObserveSettings
import com.example.cartproject.domain.settings.ReminderStatus
import com.example.cartproject.domain.settings.SetStudyGestures
import com.example.cartproject.domain.settings.SetThemePreference
import com.example.cartproject.domain.settings.ThemePreference
import com.example.cartproject.domain.settings.UpdateSettings
import com.example.cartproject.presentation.theme.ZapomniTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.koin.compose.KoinIsolatedContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.koinApplication
import org.koin.dsl.module

class SettingsScreenTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun retriesThemeWriteAndShowsTheSavedSelection() {
        val store = object : JourneySettingsStore() {
            var attempts = 0

            override suspend fun saveTheme(preference: ThemePreference): Outcome<Unit> {
                attempts++
                return if (attempts == 1) {
                    Outcome.Failure(AppError.LocalWrite)
                } else {
                    super.saveTheme(preference)
                }
            }
        }
        val dependencies = koinApplication {
            modules(
                module {
                    viewModel {
                        SettingsViewModel(
                            ObserveSettings(store),
                            SetStudyGestures(store),
                            SetThemePreference(store),
                        )
                    }
                    viewModel {
                        val update =
                            UpdateSettings(store) { Outcome.Success(ReminderStatus.Disabled) }
                        ReminderSettingsViewModel(ObserveSettings(store), update) {
                            Outcome.Success(ReminderStatus.Disabled)
                        }
                    }
                },
            )
        }
        try {
            rule.setContent {
                KoinIsolatedContext(context = dependencies) {
                    ZapomniTheme { SettingsScreen() }
                }
            }
            rule.onNodeWithText("Тема · Как в системе").performClick()
            rule.onNodeWithText("Тёмная").performClick()
            rule.onNodeWithText("Не удалось сохранить настройки").assertIsDisplayed()
            rule.onNodeWithText("Тема · Как в системе").assertIsDisplayed()
            rule.onNodeWithText("Повторить").performClick()
            rule.onNodeWithText("Тема · Тёмная").assertIsDisplayed()
            rule.onNodeWithText("Не удалось сохранить настройки").assertDoesNotExist()
            rule.runOnIdle { assertEquals(2, store.attempts) }
        } finally {
            dependencies.close()
        }
    }
}
