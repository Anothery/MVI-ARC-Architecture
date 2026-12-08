package dev.mviarc.sample

import dev.mviarc.Reducer
import dev.mviarc.reduceOnlyIf

internal object SettingsReducer : Reducer<SettingsState, SettingsAction> {
    override fun reduce(state: SettingsState, action: SettingsAction): SettingsState =
        when (action) {
            SettingsAction.Load -> SettingsState.Loading
            SettingsAction.LoadFailed ->
                reduceOnlyIf(state, SettingsState.Loading::class) { SettingsState.Unavailable }
            is SettingsAction.Loaded -> SettingsState.Ready(action.minutes)
            is SettingsAction.Edit,
            is SettingsAction.ShowIdeas,
            is SettingsAction.Reset,
            is SettingsAction.Save -> state
        }
}
