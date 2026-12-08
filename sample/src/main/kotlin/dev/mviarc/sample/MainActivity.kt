package dev.mviarc.sample

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.mviarc.compose.ProcessorScreen

class MainActivity : ComponentActivity() {
    private val model by viewModels<SettingsViewModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) {
                    ProcessorScreen(
                        model.processor,
                        onEvent = { event ->
                            when (event) {
                                SettingsEvent.SAVED ->
                                    Toast.makeText(this, R.string.saved, Toast.LENGTH_SHORT).show()
                            }
                        },
                        content = { state, dispatch -> SettingsPane(state, dispatch) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsPane(state: SettingsState, dispatch: (SettingsAction) -> Unit) {
    Column(
        modifier = Modifier.safeDrawingPadding().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineLarge)
        when (state) {
            SettingsState.Loading -> CircularProgressIndicator()
            SettingsState.Unavailable -> {
                Text(stringResource(R.string.could_not_load))
                Button({ dispatch(SettingsAction.Load) }) { Text(stringResource(R.string.retry)) }
            }
            is SettingsState.Ready -> {
                val edit = SettingsAction.Edit(stringResource(R.string.session_length))
                val ideasTitle = stringResource(R.string.session_ideas)
                val reset =
                    SettingsAction.Reset(
                        title = stringResource(R.string.reset_title),
                        message =
                            pluralStringResource(
                                R.plurals.reset_message,
                                DEFAULT_MINUTES,
                                DEFAULT_MINUTES,
                            ),
                        confirm = stringResource(R.string.reset),
                        cancel = stringResource(android.R.string.cancel),
                    )
                Card(Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(edit.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            pluralStringResource(R.plurals.minutes, state.minutes, state.minutes),
                            style = MaterialTheme.typography.displaySmall,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button({ dispatch(edit) }) { Text(stringResource(R.string.edit)) }
                    TextButton(
                        onClick = { dispatch(reset) },
                        enabled = state.minutes != DEFAULT_MINUTES,
                    ) {
                        Text(reset.confirm)
                    }
                }
                TextButton(onClick = { dispatch(SettingsAction.ShowIdeas(ideasTitle)) }) {
                    Text(ideasTitle)
                }
            }
        }
    }
}
