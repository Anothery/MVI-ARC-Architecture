package dev.mviarc.sample

import dev.mviarc.MviAction
import dev.mviarc.MviSingleEvent
import dev.mviarc.MviState

internal const val DEFAULT_MINUTES = 25
internal val sessionMinutes = 1..180

internal sealed interface SettingsState : MviState {
    data object Loading : SettingsState

    data object Unavailable : SettingsState

    data class Ready(val minutes: Int) : SettingsState
}

internal sealed interface SettingsAction : MviAction {
    data object Load : SettingsAction

    data object LoadFailed : SettingsAction

    data class Loaded(val minutes: Int) : SettingsAction

    data class Edit(val title: String) : SettingsAction

    data class ShowIdeas(val title: String) : SettingsAction

    data class Reset(
        val title: String,
        val message: String,
        val confirm: String,
        val cancel: String,
    ) : SettingsAction

    data class Save(val minutes: Int) : SettingsAction
}

internal enum class SettingsEvent : MviSingleEvent {
    SAVED
}

internal interface SessionPreferences {
    suspend fun readMinutes(): Int

    suspend fun saveMinutes(minutes: Int)
}
