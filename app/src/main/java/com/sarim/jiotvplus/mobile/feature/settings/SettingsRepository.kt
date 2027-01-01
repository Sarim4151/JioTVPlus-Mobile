package com.sarim.jiotvplus.mobile.feature.settings

import com.sarim.jiotvplus.mobile.core.storage.PreferencesStore
import com.sarim.jiotvplus.mobile.core.storage.UserSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

interface SettingsRepository {
    val settings: StateFlow<UserSettings>
    fun update(transform: (UserSettings) -> UserSettings)
    fun reset()
}

class DefaultSettingsRepository(
    private val preferencesStore: PreferencesStore
) : SettingsRepository {
    private val _settings = MutableStateFlow(preferencesStore.loadSettings())
    override val settings: StateFlow<UserSettings> = _settings.asStateFlow()

    override fun update(transform: (UserSettings) -> UserSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        preferencesStore.saveSettings(next)
    }

    override fun reset() {
        val defaults = UserSettings()
        _settings.value = defaults
        preferencesStore.saveSettings(defaults)
    }
}
