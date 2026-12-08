package dev.mviarc.sample

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.mviarc.Processor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    internal val processor =
        Processor(
                scope = viewModelScope,
                initial = SettingsState.Loading,
                reducer = SettingsReducer,
                handler =
                    SettingsActionHandler(
                        preferences = LocalSessionPreferences(application),
                        ideas = DemoSessionIdeasInteractor,
                    ),
            )
            .apply { start(SettingsAction.Load) }
}

private class LocalSessionPreferences(context: Context) : SessionPreferences {
    private val store = context.getSharedPreferences("focus", Context.MODE_PRIVATE)

    override suspend fun readMinutes(): Int =
        withContext(Dispatchers.IO) { store.getInt(KEY, DEFAULT_MINUTES).coerceIn(sessionMinutes) }

    override suspend fun saveMinutes(minutes: Int) =
        withContext(Dispatchers.IO) {
            val update = store.edit().putInt(KEY, minutes)
            check(update.commit()) { "Could not save the session length" }
        }

    private companion object {
        const val KEY = "session_minutes"
    }
}
