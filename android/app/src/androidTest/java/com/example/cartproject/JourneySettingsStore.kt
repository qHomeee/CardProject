package com.example.cartproject

import com.example.cartproject.domain.Outcome
import com.example.cartproject.domain.settings.ReminderPreference
import com.example.cartproject.domain.settings.SettingsStore
import com.example.cartproject.domain.settings.ThemePreference
import com.example.cartproject.domain.settings.UserSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

internal open class JourneySettingsStore : SettingsStore {
    private val settings = MutableStateFlow(UserSettings())

    override fun observe() = settings.map { Outcome.Success(it) }

    override suspend fun save(settings: UserSettings): Outcome<Unit> {
        this.settings.value = settings
        return Outcome.Success(Unit)
    }

    override suspend fun saveGesturesEnabled(enabled: Boolean): Outcome<Unit> {
        settings.update { it.copy(gesturesEnabled = enabled) }
        return Outcome.Success(Unit)
    }

    override suspend fun saveTheme(preference: ThemePreference): Outcome<Unit> {
        settings.update { it.copy(theme = preference) }
        return Outcome.Success(Unit)
    }

    override suspend fun saveReminder(preference: ReminderPreference): Outcome<Unit> {
        settings.update { it.copy(reminder = preference) }
        return Outcome.Success(Unit)
    }
}
