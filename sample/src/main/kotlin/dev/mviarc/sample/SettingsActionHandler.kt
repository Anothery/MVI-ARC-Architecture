package dev.mviarc.sample

import dev.mviarc.ActionHandler
import dev.mviarc.Alert
import dev.mviarc.Effects
import dev.mviarc.handleOnlyIf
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
                handleOnlyIf(state, SettingsState.Ready::class) { ready ->
                    effects.show(
                        Alert.Duration(
                            action.title,
                            sessionMinutes,
                            ready.minutes,
                            selected = SettingsAction::Save,
                        )
                    )
                }
            is SettingsAction.ShowIdeas ->
                handleOnlyIf(state, SettingsState.Ready::class) { ready ->
                    val lines = ideas.ideasFor(ready.minutes)
                    effects.show(
                        Alert.Dialog(title = action.title, message = lines.joinToString("\n"))
                    )
                }
            is SettingsAction.Reset ->
                handleOnlyIf(state, SettingsState.Ready::class) {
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
                handleOnlyIf(state, SettingsState.Ready::class) {
                    if (action.minutes !in sessionMinutes) return@handleOnlyIf
                    effects.withProgress { preferences.saveMinutes(action.minutes) } ?: return@handleOnlyIf
                    effects.dispatch(SettingsAction.Loaded(action.minutes))
                    effects.emit(SettingsEvent.SAVED)
                }
            SettingsAction.LoadFailed,
            is SettingsAction.Loaded -> Unit
        }
    }
}
