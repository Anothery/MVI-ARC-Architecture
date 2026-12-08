package dev.mviarc.sample

import dev.mviarc.Reducer

internal object SettingsReducer : Reducer<Settings, SettingsAction> {
    override fun reduce(state: Settings, action: SettingsAction): Settings =
        when (action) {
            SettingsAction.Load -> Settings.Loading
            SettingsAction.LoadFailed -> Settings.Unavailable
            is SettingsAction.Loaded -> Settings.Ready(action.minutes)
            is SettingsAction.Edit,
            is SettingsAction.Reset,
            is SettingsAction.Save -> state
        }
}
