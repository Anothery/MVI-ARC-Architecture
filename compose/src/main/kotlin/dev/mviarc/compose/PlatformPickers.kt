package dev.mviarc.compose

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.DialogInterface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import dev.mviarc.Alert
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

@Composable
internal fun DatePrompt(alert: Alert.Date<*>, dismiss: () -> Unit, select: (LocalDate) -> Unit) {
    val context = LocalContext.current
    val onDismiss by rememberUpdatedState(dismiss)
    val onSelect by rememberUpdatedState(select)
    DisposableEffect(context, alert) {
        val initial = alert.initial
        val dialog =
            DatePickerDialog(
                context,
                { _, year, month, day -> onSelect(LocalDate.of(year, month + 1, day)) },
                initial.year,
                initial.monthValue - 1,
                initial.dayOfMonth,
            )
        fun millis(date: LocalDate) =
            date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        dialog.datePicker.minDate = millis(alert.range.start)
        dialog.datePicker.maxDate = millis(alert.range.endInclusive)
        dialog.setTitle(alert.title)
        dialog.setOnCancelListener { onDismiss() }
        dialog.show()
        dialog.getButton(DialogInterface.BUTTON_NEGATIVE).setOnClickListener { onDismiss() }
        onDispose { dialog.dismiss() }
    }
}

@Composable
internal fun TimePrompt(
    title: String,
    initial: LocalTime,
    use24HourClock: Boolean,
    dismiss: () -> Unit,
    select: (LocalTime) -> Unit,
) {
    val context = LocalContext.current
    val onDismiss by rememberUpdatedState(dismiss)
    val onSelect by rememberUpdatedState(select)
    DisposableEffect(context, title, initial, use24HourClock) {
        val dialog =
            TimePickerDialog(
                context,
                { _, hour, minute -> onSelect(LocalTime.of(hour, minute)) },
                initial.hour,
                initial.minute,
                use24HourClock,
            )
        dialog.setTitle(title)
        dialog.setOnCancelListener { onDismiss() }
        dialog.show()
        dialog.getButton(DialogInterface.BUTTON_NEGATIVE).setOnClickListener { onDismiss() }
        onDispose { dialog.dismiss() }
    }
}

@Composable
internal fun TimeRangePrompt(
    alert: Alert.TimeRange<*>,
    dismiss: () -> Unit,
    select: (LocalTime, LocalTime) -> Unit,
) {
    var start by rememberSaveable { mutableStateOf<LocalTime?>(null) }
    val from = start
    key(from) {
        val label = if (from == null) R.string.start_time else R.string.end_time
        TimePrompt(
            stringResource(label, alert.title),
            if (from == null) alert.start else alert.end,
            alert.use24HourClock,
            dismiss,
        ) { time ->
            if (from == null) start = time else select(from, time)
        }
    }
}
