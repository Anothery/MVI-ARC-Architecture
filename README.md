# MVI ARC Architecture

**ARC** stands for **ActionHandler, Reducer, Contract**. A screen defines its state, actions and one-off events in a Kotlin contract. The reducer computes the next state. The action handler runs effects. A processor connects both to the view.

## A settings screen built with ARC

Tap **Edit length**, enter **45**, then tap **OK**. The sample saves the preference, updates the session length and shows a toast.

<p>
  <img src="docs/images/focus-settings.png" width="355" alt="Focus settings showing a 25-minute session and the Edit length button">
  <img src="docs/images/session-length.png" width="355" alt="The session length dialog with 45 entered and Cancel and OK buttons">
</p>

### From a tap to a new state

![A save action travels from the view through the processor and reducer to the action handler. A successful write dispatches Loaded(45), which updates the screen. The SAVED event triggers a toast.](docs/images/save-flow.svg)

The reducer keeps `Ready(25)` while the write is in progress. When the action handler dispatches `Loaded(45)`, the reducer publishes `Ready(45)` to the view. The toast uses the event stream, which has no replay. [Reducer](sample/src/main/kotlin/dev/mviarc/sample/SettingsReducer.kt) · [Action handler](sample/src/main/kotlin/dev/mviarc/sample/SettingsActionHandler.kt) · [Compose screen](sample/src/main/kotlin/dev/mviarc/sample/MainActivity.kt)

Actions are reduced in dispatch order. Handlers run one at a time and receive the state produced by their action. The processor can reduce the next action while a handler is suspended.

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

## Build a counter screen

**Add one** updates the count. **Reset** asks for confirmation. Confirming resets the count to zero and shows a toast. Put the following declarations in `MainActivity.kt` in a Compose app with Material 3 and AndroidX Activity and ViewModel. [Sample Gradle dependencies](sample/build.gradle.kts)

<img src="docs/images/counter.png" width="220" alt="The running counter showing a count of one with Add one and Reset buttons">

<details>
<summary>Imports for MainActivity.kt</summary>

```kotlin
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.mviarc.ActionHandler
import dev.mviarc.Alert
import dev.mviarc.Processor
import dev.mviarc.Reducer
import dev.mviarc.compose.ProcessorScreen
```

</details>

### Contract

```kotlin
data class CounterState(val count: Int = 0)

enum class CounterAction { AddOne, RequestReset, ConfirmReset }
enum class CounterEvent { ResetDone }
```

### Reducer and action handler

```kotlin
val counterReducer = Reducer<CounterState, CounterAction> { state, action ->
    when (action) {
        CounterAction.AddOne -> state.copy(count = state.count + 1)
        CounterAction.RequestReset -> state
        CounterAction.ConfirmReset -> CounterState()
    }
}

val counterHandler = ActionHandler<CounterState, CounterAction, CounterEvent> { _, action, effects ->
    when (action) {
        CounterAction.AddOne -> Unit
        CounterAction.RequestReset -> effects.show(
            Alert.Dialog(
                title = "Reset the count?",
                confirm = Alert.Button("Reset", CounterAction.ConfirmReset),
                cancelLabel = "Cancel",
            )
        )
        CounterAction.ConfirmReset -> effects.emit(CounterEvent.ResetDone)
    }
}
```

### ViewModel and Compose UI

`ProcessorScreen` renders the state, hosts the confirmation dialog and delivers events while the screen is started. Dismissing the dialog leaves the count unchanged. The host accepts a response once and ignores taps from a dialog that has been replaced.

```kotlin
class CounterViewModel : ViewModel() {
    val processor = Processor(viewModelScope, CounterState(), counterReducer, counterHandler)
}

class MainActivity : ComponentActivity() {
    private val model by viewModels<CounterViewModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                ProcessorScreen(model.processor, onEvent = { event ->
                    when (event) {
                        CounterEvent.ResetDone ->
                            Toast.makeText(this, "Count reset", Toast.LENGTH_SHORT).show()
                    }
                }) { state, dispatch ->
                    Column(Modifier.safeDrawingPadding().padding(24.dp)) {
                        Text("Count: ${state.count}", style = MaterialTheme.typography.headlineMedium)
                        Button(onClick = { dispatch(CounterAction.AddOne) }) { Text("Add one") }
                        TextButton(
                            onClick = { dispatch(CounterAction.RequestReset) },
                            enabled = state.count != 0,
                        ) { Text("Reset") }
                    }
                }
            }
        }
    }
}
```

### Test the screen logic

```kotlin
import dev.mviarc.testing.ProcessorFixture
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class CounterTest {
    @Test fun addingOneUpdatesTheCount() = runTest {
        val screen = ProcessorFixture(this, CounterState(), counterReducer, counterHandler)

        screen.dispatch(CounterAction.AddOne)

        assertEquals(CounterState(count = 1), screen.state.feature)
    }
}
```

For isolated handler tests, `RecordingEffects` captures dispatched actions, events and alerts.

## Loading, saving and alerts

The [settings sample](sample) adds persistent storage. Its ViewModel calls `processor.start(SettingsAction.Load)` once per processor. On a successful save, the handler dispatches the stored value and emits a one-off event.

```kotlin
effects.withProgress { preferences.saveMinutes(action.minutes) } ?: return
effects.dispatch(SettingsAction.Loaded(action.minutes))
effects.emit(SettingsEvent.SAVED)
```

`withProgress` shows progress for at least 400 ms and times out after 10 seconds by default. The Compose host also supports messages, confirmations, choices, errors, and date, time, time-range and duration pickers. [Alert types](core/src/main/kotlin/dev/mviarc/Alert.kt) · [Settings tests](sample/src/test/kotlin/dev/mviarc/sample/SettingsTest.kt)

A ViewModel keeps the processor across configuration changes. Cancelling its scope stops the processor and its Flow subscriptions. In a Fragment or bottom sheet, host `ProcessorScreen` in a `ComposeView` with `DisposeOnViewTreeLifecycleDestroyed`. A custom View can collect `processor.state` and `processor.events` inside `repeatOnLifecycle`.

## Run the sample

Use JDK 17 and Android SDK 36. The Android modules support API 26 and above. Run these commands from the library checkout.

```sh
./gradlew :core:test :testing:test :sample:testDebugUnitTest --continue
./gradlew :sample:installDebug
```

Open **Focus settings** on the device. On Windows, use `gradlew.bat`.

## License

[MIT](LICENSE)
