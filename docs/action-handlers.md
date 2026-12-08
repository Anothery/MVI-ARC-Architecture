# Working with action handlers

These examples use the [settings screen contract](../README.md#define-the-screen-contract).

## Observe a repository flow

Suppose the session length can change on another screen and the repository exposes `observeMinutes(): Flow<Int>`. In the handler's `Load` branch, call `observeMinutes(preferences.observeMinutes(), effects)`. Each repository update dispatches the same `Loaded` action the reducer already handles.

```kotlin
// SettingsActionHandler members
private var minutesJob: Job? = null

private suspend fun observeMinutes(
    minutes: Flow<Int>,
    effects: Effects<SettingsAction, SettingsEvent>,
) {
    minutesJob?.cancelAndJoin()
    minutesJob = effects.launchIn(
        minutes.onEach { value -> effects.dispatch(SettingsAction.Loaded(value)) }
    )
}
```

`effects.launchIn` returns a `Job` immediately, so the handler can process the next action while the flow stays active. A second `Load` cancels the previous subscription before starting another. Closing the processor or cancelling its owner scope cancels the active subscription.

## Handle a save that returns an error value

`withProgress` shows progress for at least 400 ms by default. A timeout (10 s by default) shows a network error. An exception from the write shows a logic error. In either case the call returns `null`. Coroutine cancellation propagates.

Some repositories report failure as a value. For a writer that returns `SaveResult.SAVED`, `OFFLINE` or `REJECTED`, handle that result in the `Save` branch. Only a successful write should update the duration and tell the view to show a toast.

```kotlin
is SettingsAction.Save -> handleOnlyIf(state, SettingsState.Ready::class) {
    if (action.minutes !in sessionMinutes) return@handleOnlyIf
    val result = effects.withProgress { writer.save(action.minutes) } ?: return@handleOnlyIf
    when (result) {
        SaveResult.SAVED -> {
            effects.dispatch(SettingsAction.Loaded(action.minutes))
            effects.emit(SettingsEvent.SAVED)
        }
        SaveResult.OFFLINE -> effects.show(Alert.Error(Alert.Failure.NETWORK))
        SaveResult.REJECTED -> effects.show(Alert.Error(Alert.Failure.LOGIC))
    }
}
```

Use an alert when the user needs to respond. `ProcessorScreen` renders it from `processor.state`, so a confirmation dialog survives rotation with the same ViewModel. An alert button carries a feature action, and the processor ignores a response to an alert that has already closed or been replaced. Use an event for a transient effect such as the saved toast. Events emitted with no active collector are dropped.

## Test a handler without Compose

`RecordingEffects` from `dev.mviarc:testing` records dispatched actions, emitted events and alerts shown or cleared. This test belongs in the sample's `SettingsTest`, which supplies the in-memory preferences. A tap during loading must skip the interactor and leave the screen without a dialog.

```kotlin
@Test
fun tappingIdeasWhileLoadingSkipsTheInteractor() = runTest {
    val effects = RecordingEffects<SettingsAction, SettingsEvent>(backgroundScope)
    val handler = SettingsActionHandler(
        preferences = MemoryPreferences(),
        ideas = SessionIdeasInteractor { error("Unexpected request for ideas") },
    )

    handler.handle(SettingsState.Loading, SettingsAction.ShowIdeas("Session ideas"), effects)

    assertTrue(effects.shown.isEmpty())
}
```

For a handler that launches a flow, pass `backgroundScope` to `RecordingEffects` and call `runCurrent()` to run pending emissions before asserting on `effects.actions`. When the assertion depends on both the reducer and handler, use `ProcessorFixture` to dispatch actions and inspect `state.feature`, `state.alert` and `events`. [Flow test](../testing/src/test/kotlin/dev/mviarc/testing/RecordingEffectsTest.kt) · [Screen tests](../sample/src/test/kotlin/dev/mviarc/sample/SettingsTest.kt)
