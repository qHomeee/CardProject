package com.example.cartproject

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.cartproject.data.settings.StudyReminderController
import com.example.cartproject.domain.Outcome
import com.example.cartproject.domain.settings.ObserveSettings
import com.example.cartproject.domain.settings.ThemePreference
import com.example.cartproject.domain.settings.UserSettings
import com.example.cartproject.presentation.catalog.CatalogViewModel
import com.example.cartproject.presentation.decks.MyDecksViewModel
import com.example.cartproject.presentation.navigation.ZapomniApp
import com.example.cartproject.presentation.theme.ZapomniTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch

/** Открывает стартовый экран приложения. */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val catalogViewModel: CatalogViewModel by viewModels()
    private val myDecksViewModel: MyDecksViewModel by viewModels()

    @Inject
    lateinit var observeSettings: ObserveSettings

    @Inject
    internal lateinit var reminders: StudyReminderController

    override fun onResume() {
        super.onResume()
        lifecycleScope.launch { reminders.restoreSchedule() }
    }

    /** Применяет сохранённую тему и открывает граф навигации. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val settingsFlow = observeSettings()
        setContent {
            val saved by settingsFlow.collectAsStateWithLifecycle(Outcome.Success(UserSettings()))
            val preference = (saved as? Outcome.Success)?.value?.theme ?: ThemePreference.System
            val darkTheme = when (preference) {
                ThemePreference.System -> isSystemInDarkTheme()
                ThemePreference.Light -> false
                ThemePreference.Dark -> true
            }
            SideEffect {
                val bars = WindowCompat.getInsetsController(window, window.decorView)
                bars.isAppearanceLightStatusBars = !darkTheme
                bars.isAppearanceLightNavigationBars = !darkTheme
            }
            ZapomniTheme(darkTheme = darkTheme) {
                ZapomniApp(catalogViewModel, myDecksViewModel)
            }
        }
    }
}
