package dev.mviarc.sample

import dev.mviarc.ActionHandler
import dev.mviarc.Alert
import dev.mviarc.Effects
import dev.mviarc.withProgress
import kotlinx.coroutines.CancellationException

internal class SettingsActionHandler(
    private val preferences: SessionPreferences,
    private val ideas: SessionIdeasInteractor,
) : ActionHandler<SettingsState, SettingsAction, SettingsEvent> {
    override suspend fun handle(
        state: SettingsState,
        action: SettingsAction,
        effects: Effects<SettingsAction, SettingsEvent>,
    ) {
        when (action) {
            SettingsAction.Load -> {
                val minutes =
                    try {
                        preferences.readMinutes()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        effects.dispatch(SettingsAction.LoadFailed)
                        return
                    }
                effects.dispatch(SettingsAction.Loaded(minutes))
            }
            is SettingsAction.Edit ->
                if (state is SettingsState.Ready) {
                    effects.show(
                        Alert.Duration(
                            action.title,
                            sessionMinutes,
                            state.minutes,
                            selected = SettingsAction::Save,
                        )
                    )
                }
            is SettingsAction.ShowIdeas ->
                if (state is SettingsState.Ready) {
                    val lines = ideas.ideasFor(state.minutes)
                    effects.show(
                        Alert.Dialog(title = action.title, message = lines.joinToString("\n"))
                    )
                }
            is SettingsAction.Reset ->
                if (state is SettingsState.Ready) {
                    effects.show(
                        Alert.Dialog(
                            title = action.title,
                            message = action.message,
                            confirm =
                                Alert.Button(action.confirm, SettingsAction.Save(DEFAULT_MINUTES)),
                            cancelLabel = action.cancel,
                        )
                    )
                }
            is SettingsAction.Save ->
                if (state is SettingsState.Ready && action.minutes in sessionMinutes) {
                    effects.withProgress { preferences.saveMinutes(action.minutes) } ?: return
                    effects.dispatch(SettingsAction.Loaded(action.minutes))
                    effects.emit(SettingsEvent.SAVED)
                }
            SettingsAction.LoadFailed,
            is SettingsAction.Loaded -> Unit
        }
    }
}
