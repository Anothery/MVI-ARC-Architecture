# MVI ARC Architecture

**ARC** stands for **ActionHandler, Reducer, Contract**. A screen’s Kotlin contract defines its **state**, the **actions** it accepts and the one-off **events** it emits. For every action, the processor runs the reducer, publishes the resulting state, and passes that state and the same action to the action handler. The handler can read or write data, show an alert, or dispatch another action.

![Saving a session length. Save(45) keeps Ready(25) until the write succeeds. Loaded(45) then updates the view, and a separate SAVED event triggers a toast.](docs/images/save-flow.svg)

In this example, the screen shows 25 minutes. Confirming 45 in the picker requests a write. The displayed value changes when the write succeeds.

## Define the screen contract

The feature declares its own types. `SettingsState` implements `MviState`, `SettingsAction` implements `MviAction`, and `SettingsEvent` implements `MviSingleEvent`. The processor, reducer and action handler enforce these bounds at compile time. Import the markers from `dev.mviarc`. When migrating a screen that used `Int` or `String` directly, wrap each value in a feature type that implements the appropriate marker and recompile the consumer.

| Contract type | In the settings screen |
| --- | --- |
| `SettingsState` | The UI renders a spinner, a retry button or the saved duration. Only `Ready` carries `minutes`. |
| `SettingsAction` | The view sends `Edit`. The picker returns `Save(45)`. After writing the preference, the handler dispatches `Loaded(45)`. |
| `SettingsEvent` | `SAVED` tells the active view to show a toast once. A recreated view gets the latest state without replaying the toast. |

**SettingsContract.kt**

```kotlin
internal const val DEFAULT_MINUTES = 25
internal val sessionMinutes = 1..180

internal sealed interface SettingsState : MviState {
    data object Loading : SettingsState
    data class Ready(val minutes: Int) : SettingsState
    data object Unavailable : SettingsState
}

internal sealed interface SettingsAction : MviAction {
    data object Load : SettingsAction
    data class Edit(val title: String) : SettingsAction
    data class ShowIdeas(val title: String) : SettingsAction
    data class Save(val minutes: Int) : SettingsAction
    data class Reset(
        val title: String,
        val message: String,
        val confirm: String,
        val cancel: String,
    ) : SettingsAction

    data class Loaded(val minutes: Int) : SettingsAction
    data object LoadFailed : SettingsAction
}

internal enum class SettingsEvent : MviSingleEvent { SAVED }
```

## Reduce the action

`Save(45)` leaves the current state in place. The same `Loaded(minutes)` action supplies the initial value after a read and the new value after a successful write.

Use `reduceOnlyIf` for transitions that belong to one phase. Here a load failure moves `Loading` to `Unavailable`. A failure received after the screen is already `Ready` leaves that state intact.

**SettingsReducer.kt**

```kotlin
import dev.mviarc.reduceOnlyIf

internal object SettingsReducer : Reducer<SettingsState, SettingsAction> {
    override fun reduce(state: SettingsState, action: SettingsAction): SettingsState =
        when (action) {
            SettingsAction.Load -> SettingsState.Loading
            is SettingsAction.Loaded -> SettingsState.Ready(action.minutes)
            SettingsAction.LoadFailed ->
                reduceOnlyIf(state, SettingsState.Loading::class) { SettingsState.Unavailable }
            is SettingsAction.Edit, is SettingsAction.ShowIdeas,
            is SettingsAction.Reset, is SettingsAction.Save -> state
        }
}
```

## Handle effects

### Inject a demo interactor

Tap **Session ideas** on a 25-minute session. The handler passes `state.minutes` to the interactor and displays each returned string on a separate line in an `Alert.Dialog`.

**SessionIdeasInteractor.kt**

```kotlin
internal fun interface SessionIdeasInteractor {
    fun ideasFor(minutes: Int): List<String>
}

internal object DemoSessionIdeasInteractor : SessionIdeasInteractor {
    override fun ideasFor(minutes: Int): List<String> =
        listOf("$minutes-minute writing sprint", "Review notes from the last session")
}
```

The sample constructs `SettingsActionHandler(preferences, DemoSessionIdeasInteractor)`. A handler test can supply its own `SessionIdeasInteractor` to check which duration was requested and which lines appear in the dialog. [Sample wiring](sample/src/main/kotlin/dev/mviarc/sample/SettingsViewModel.kt) · [Handler tests](sample/src/test/kotlin/dev/mviarc/sample/SettingsTest.kt)

### Handle screen actions

The picker and the reset dialog both return a `Save` action, so both go through the same write. If the write fails, `withProgress` shows an error and the handler skips the success action and toast.

`handleOnlyIf(state, SettingsState.Ready::class)` runs its suspend block only in `Ready` and passes the typed state to the block. A `ShowIdeas` action received during loading skips the interactor call.

**SettingsActionHandler.kt**

```kotlin
import dev.mviarc.handleOnlyIf

internal interface SessionPreferences {
    suspend fun readMinutes(): Int
    suspend fun saveMinutes(minutes: Int)
}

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
                val minutes = try {
                    preferences.readMinutes()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    effects.dispatch(SettingsAction.LoadFailed)
                    return
                }
                effects.dispatch(SettingsAction.Loaded(minutes))
            }

            is SettingsAction.Edit -> handleOnlyIf(state, SettingsState.Ready::class) { ready ->
                effects.show(Alert.Duration(
                    title = action.title,
                    minutes = sessionMinutes,
                    initialMinutes = ready.minutes,
                    selected = SettingsAction::Save,
                ))
            }

            is SettingsAction.ShowIdeas -> handleOnlyIf(state, SettingsState.Ready::class) { ready ->
                val lines = ideas.ideasFor(ready.minutes)
                effects.show(Alert.Dialog(title = action.title, message = lines.joinToString("\n")))
            }

            is SettingsAction.Reset -> handleOnlyIf(state, SettingsState.Ready::class) {
                effects.show(Alert.Dialog(
                    title = action.title,
                    message = action.message,
                    confirm = Alert.Button(action.confirm, SettingsAction.Save(DEFAULT_MINUTES)),
                    cancelLabel = action.cancel,
                ))
            }

            is SettingsAction.Save -> handleOnlyIf(state, SettingsState.Ready::class) {
                if (action.minutes !in sessionMinutes) return@handleOnlyIf
                effects.withProgress { preferences.saveMinutes(action.minutes) } ?: return@handleOnlyIf
                effects.dispatch(SettingsAction.Loaded(action.minutes))
                effects.emit(SettingsEvent.SAVED)
            }

            is SettingsAction.Loaded, SettingsAction.LoadFailed -> Unit
        }
    }
}
```

## Connect the processor to Compose

The screen takes a ready-to-use processor. Here `injectMviProcessor()` is an app-local function. It obtains the processor from the screen's ViewModel, so recomposition and rotation reuse the same instance. The owner supplies `viewModelScope`, the initial `Loading` state, the reducer and the handler. `start(SettingsAction.Load)` accepts only the first call on that processor. The retry button calls `dispatch(SettingsAction.Load)` to request a fresh read. [Processor wiring in the sample](sample/src/main/kotlin/dev/mviarc/sample/SettingsViewModel.kt)

**SettingsProcessor.kt**

```kotlin
import androidx.lifecycle.viewmodel.compose.viewModel

internal typealias SettingsProcessor = Processor<SettingsState, SettingsAction, SettingsEvent>

@Composable
internal fun injectMviProcessor(): SettingsProcessor =
    viewModel<SettingsViewModel>().processor
```

**SettingsScreen.kt**

```kotlin
@Composable
internal fun SettingsScreen(processor: SettingsProcessor = injectMviProcessor()) {
    val context = LocalContext.current
    ProcessorScreen(
        processor = processor,
        onEvent = { event ->
            when (event) {
                SettingsEvent.SAVED ->
                    Toast.makeText(context, "Session length saved", Toast.LENGTH_SHORT).show()
            }
        },
        content = { state, dispatch -> SettingsContent(state, dispatch) },
    )
}

@Composable
private fun SettingsContent(state: SettingsState, dispatch: (SettingsAction) -> Unit) {
    Column(Modifier.safeDrawingPadding().padding(16.dp)) {
        when (state) {
            SettingsState.Loading -> CircularProgressIndicator()
            SettingsState.Unavailable -> Button(onClick = { dispatch(SettingsAction.Load) }) {
                Text("Try again")
            }
            is SettingsState.Ready -> {
                Text("Session length: ${state.minutes} min")
                Button(onClick = { dispatch(SettingsAction.Edit("Session length")) }) {
                    Text("Edit length")
                }
                TextButton(onClick = { dispatch(SettingsAction.ShowIdeas("Session ideas")) }) {
                    Text("Session ideas")
                }
                val reset = SettingsAction.Reset(
                    title = "Reset session length?",
                    message = "Use $DEFAULT_MINUTES minutes?",
                    confirm = "Reset",
                    cancel = "Cancel",
                )
                TextButton(
                    enabled = state.minutes != DEFAULT_MINUTES,
                    onClick = { dispatch(reset) },
                ) { Text("Reset") }
            }
        }
    }
}
```

`ProcessorScreen` hosts the current alert and collects events while the view is started. The sample includes localized UI labels and tests for loading, saving, retrying and cancelling a reset. [Compose UI](sample/src/main/kotlin/dev/mviarc/sample/MainActivity.kt) · [Feature tests](sample/src/test/kotlin/dev/mviarc/sample/SettingsTest.kt)

For repository flows, domain errors and tests that run without Compose, see [Working with action handlers](docs/action-handlers.md).

## Use ARC in your app

Clone the library next to your app and add it to the app's `settings.gradle.kts`.

```sh
git clone https://github.com/Anothery/MVI-ARC-Architecture.git ../mvi-arc-architecture
```

```kotlin
includeBuild("../mvi-arc-architecture")
```

For the screen above, add the following to a Material 3 Compose app. The AndroidX dependency supplies `viewModel()` for the app-local injection function.

```kotlin
dependencies {
    implementation("dev.mviarc:compose")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.4")
    testImplementation("dev.mviarc:testing")
}
```

Use `dev.mviarc:core` on its own for a Kotlin/JVM or custom UI. The Compose module includes core. To run the [Android sample](sample), use JDK 17, Android SDK 36 and a device on API 26 or later.

```sh
./gradlew :core:test :testing:test :sample:testDebugUnitTest --continue
./gradlew :sample:installDebug
```

[MIT License](LICENSE)
