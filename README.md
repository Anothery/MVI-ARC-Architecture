# MVI ARC Architecture

ARC stands for **ActionHandler, Reducer, Contract**. It is a Kotlin/JVM library for building screens with unidirectional data flow. The contract defines the screen's state, actions and one-off events. A reducer updates state. An action handler runs effects and can dispatch another action.

## How an action travels

```mermaid
flowchart LR
    UI[View] -->|dispatch action| P[Processor]
    P -->|state + action| R[Reducer]
    R -->|next feature state| S[ScreenState]
    P -->|reduced state + same action| H[ActionHandler]
    H -->|dispatch next action| P
    H -->|show or clear alert| P
    P -->|alert| S
    S -->|StateFlow| UI
    H -->|one-off event via processor| UI
```

The processor reduces actions in dispatch order. Each handler receives the state produced by its action. Handlers run one at a time. A suspended handler can keep working while subsequent actions update the screen.

In the [settings sample](sample/src/main/kotlin/dev/mviarc/sample), **Edit length** opens a duration picker. Confirming 45 minutes dispatches `Save(45)`. The handler writes the preference, dispatches `Loaded(45)` and emits a `SAVED` event. The reducer updates the session length. The view shows a toast.

## Use it in an Android project

From your app's root directory, clone the library next to it.

```sh
git clone https://github.com/Anothery/MVI-ARC-Architecture.git ../mvi-arc-architecture
```

Add the checkout to your app's `settings.gradle.kts`.

```kotlin
includeBuild("../mvi-arc-architecture")
```

Choose the modules in your app's `build.gradle.kts`. The Compose module includes the core API.

```kotlin
dependencies {
    implementation("dev.mviarc:compose")
    testImplementation("dev.mviarc:testing")
}
```

| Module | Use |
| --- | --- |
| [core](core/src/main/kotlin/dev/mviarc) | Processor, reducer, action handler, alerts and coroutine effects. Use `implementation("dev.mviarc:core")` for a JVM or custom UI. |
| [compose](compose/src/main/kotlin/dev/mviarc/compose) | Android screen binding, lifecycle-aware collection and Material dialogs. |
| [testing](testing/src/main/kotlin/dev/mviarc/testing) | Record handler output or exercise a real processor with a coroutine test scheduler. |
| [sample](sample) | Android app with a settings screen and local persistence. |

## Wire a screen

Define the [contract](sample/src/main/kotlin/dev/mviarc/sample/Settings.kt), implement the [reducer](sample/src/main/kotlin/dev/mviarc/sample/SettingsReducer.kt) and [action handler](sample/src/main/kotlin/dev/mviarc/sample/SettingsActionHandler.kt), then give the processor a screen-owned scope.

```kotlin
val processor = Processor(
    scope = viewModelScope,
    initial = Settings.Loading,
    reducer = SettingsReducer,
    handler = SettingsActionHandler(preferences),
).apply { start(SettingsAction.Load) }
```

`start` dispatches its action once per processor. Cancelling the parent scope stops the processor and its Flow subscriptions. Use a ViewModel to keep the same processor across configuration changes. Reload persistent state when the process restarts.

```kotlin
ProcessorScreen(processor, onEvent = ::handleEvent) { state, dispatch ->
    SettingsPane(state, dispatch)
}
```

In a Fragment or bottom sheet, host the same composable in a `ComposeView` and use `DisposeOnViewTreeLifecycleDestroyed` for the composition. A custom View can collect `processor.state` and `processor.events` inside `repeatOnLifecycle`.

### Alerts and events

`ScreenState` holds both the feature state and the current alert. A confirmation button carries a feature action. Dismissing the dialog can also dispatch an action. The host accepts a response once and ignores taps from an alert that has since been replaced.

```kotlin
effects.show(Alert.Dialog(
    title = "Reset session length?",
    confirm = Alert.Button("Reset", SettingsAction.Save(25)),
    cancelLabel = "Cancel",
))
```

The included host renders messages, confirmations, choices, progress, errors, and date, time, time-range and duration pickers. Use `effects.withProgress { ... }` around suspend work. Its defaults are a 400 ms minimum display time and a 10 second timeout. Use `effects.emit(event)` for one-off UI work such as a toast. Events reach active collectors and have no replay.

### Test a feature

`RecordingEffects` captures actions, events and alerts from an isolated handler. `ProcessorFixture` runs the reducer and handler together on the scheduler supplied by `runTest`.

```kotlin
@Test fun loadSettings() = runTest {
    val screen = ProcessorFixture(this, Settings.Loading, SettingsReducer,
        SettingsActionHandler(MemoryPreferences(minutes = 40)))

    screen.dispatch(SettingsAction.Load)

    assertEquals(Settings.Ready(40), screen.state.feature)
}
```

The [sample tests](sample/src/test/kotlin/dev/mviarc/sample/SettingsTest.kt) cover saving, cancelling a reset, retrying a failed load and handling a failed write.

## Run the sample

Use JDK 17 and Android SDK 36. The Android modules support API 26 and above. Run these commands from the library checkout.

```sh
./gradlew :core:test :testing:test :sample:testDebugUnitTest --continue
./gradlew :sample:installDebug
```

Open **Focus settings** on the device. On Windows, use `gradlew.bat`.

## License

[MIT](LICENSE)
