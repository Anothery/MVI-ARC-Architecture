package dev.mviarc.compose

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.mviarc.Alert
import dev.mviarc.MviAction

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <A : MviAction> AlertHost(alert: Alert<A>?, respond: (Alert<A>, A?) -> Unit) {
    if (alert == null) return
    val dismiss = { respond(alert, alert.onDismiss) }
    key(alert) {
        when (alert) {
            is Alert.Progress ->
                AlertDialog(
                    onDismissRequest = {},
                    confirmButton = {},
                    title = { Text(alert.title ?: stringResource(R.string.progress)) },
                    text = {
                        Column {
                            alert.message?.let { Text(it) }
                            val fraction = alert.fraction
                            if (fraction == null) CircularProgressIndicator()
                            else LinearProgressIndicator(progress = { fraction })
                        }
                    },
                )
            is Alert.Error ->
                AlertDialog(
                    onDismissRequest = dismiss,
                    text = {
                        Text(
                            stringResource(
                                when (alert.kind) {
                                    Alert.Failure.NETWORK -> R.string.network_error
                                    Alert.Failure.LOGIC -> R.string.logic_error
                                }
                            )
                        )
                    },
                    confirmButton = { Ok(dismiss) },
                )
            is Alert.Dialog ->
                AlertDialog(
                    onDismissRequest = dismiss,
                    title = { Text(alert.title) },
                    text = { alert.message?.let { Text(it) } },
                    confirmButton = {
                        val button = alert.confirm
                        if (button == null) Ok(dismiss)
                        else TextButton({ respond(alert, button.action) }) { Text(button.label) }
                    },
                    dismissButton = {
                        Column {
                            alert.secondary?.let { button ->
                                TextButton({ respond(alert, button.action) }) { Text(button.label) }
                            }
                            alert.cancelLabel?.let { TextButton(dismiss) { Text(it) } }
                        }
                    },
                )
            is Alert.Choices ->
                ModalBottomSheet(onDismissRequest = dismiss) {
                    Text(
                        alert.title,
                        Modifier.padding(16.dp),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    LazyColumn {
                        items(alert.options) { option ->
                            TextButton(
                                onClick = { respond(alert, option.action) },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(option.label)
                            }
                        }
                    }
                }
            is Alert.Duration -> {
                var input by rememberSaveable { mutableStateOf(alert.initialMinutes.toString()) }
                val minutes = input.toIntOrNull()
                AlertDialog(
                    onDismissRequest = dismiss,
                    title = { Text(alert.title) },
                    text = {
                        OutlinedTextField(
                            value = input,
                            onValueChange = { input = it },
                            label = {
                                Text(
                                    stringResource(
                                        R.string.minutes,
                                        alert.minutes.first,
                                        alert.minutes.last,
                                    )
                                )
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = { minutes?.let { respond(alert, alert.selected(it)) } },
                            enabled = minutes != null && minutes in alert.minutes,
                        ) {
                            Text(stringResource(android.R.string.ok))
                        }
                    },
                    dismissButton = { Cancel(dismiss) },
                )
            }
            is Alert.Date -> DatePrompt(alert, dismiss) { respond(alert, alert.selected(it)) }
            is Alert.Time ->
                TimePrompt(alert.title, alert.initial, alert.use24HourClock, dismiss) {
                    respond(alert, alert.selected(it))
                }
            is Alert.TimeRange ->
                TimeRangePrompt(alert, dismiss) { start, end ->
                    respond(alert, alert.selected(start, end))
                }
        }
    }
}

@Composable
private fun Ok(click: () -> Unit) {
    TextButton(click) { Text(stringResource(android.R.string.ok)) }
}

@Composable
private fun Cancel(click: () -> Unit) {
    TextButton(click) { Text(stringResource(android.R.string.cancel)) }
}
