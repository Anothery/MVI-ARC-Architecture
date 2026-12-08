package dev.mviarc.sample

internal const val DEFAULT_MINUTES = 25
internal val sessionMinutes = 1..180

internal sealed interface Settings {
    data object Loading : Settings

    data object Unavailable : Settings

    data class Ready(val minutes: Int) : Settings
}

internal sealed interface SettingsAction {
    data object Load : SettingsAction

    data object LoadFailed : SettingsAction

    data class Loaded(val minutes: Int) : SettingsAction

    data class Edit(val title: String) : SettingsAction

    data class Reset(
        val title: String,
        val message: String,
        val confirm: String,
        val cancel: String,
    ) : SettingsAction

    data class Save(val minutes: Int) : SettingsAction
}

internal enum class SettingsEvent {
    SAVED
}

internal interface SessionPreferences {
    suspend fun readMinutes(): Int

    suspend fun saveMinutes(minutes: Int)
}
