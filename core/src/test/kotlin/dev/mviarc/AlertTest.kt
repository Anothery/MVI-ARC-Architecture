package dev.mviarc

import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.*
import org.junit.Test

class AlertTest {
    @Test
    fun pickersReturnTypedActions() {
        val day = LocalDate.of(2026, 1, 1)
        val time = LocalTime.NOON
        val date = Alert.Date("Day", day, day..day.plusWeeks(1), { it.dayOfMonth })
        val clock = Alert.Time("Time", time, { it.hour })
        val range =
            Alert.TimeRange(
                "Range",
                time,
                time.plusHours(2),
                { start, end -> end.hour - start.hour },
            )
        val duration = Alert.Duration("Length", 1..60, 25, { it })
        assertEquals(2, date.selected(day.plusDays(1)))
        assertEquals(12, clock.selected(time))
        assertEquals(2, range.selected(range.start, range.end))
        assertEquals(60, duration.selected(60))
    }

    @Test
    fun choicesAndButtonsCarryTheirOwnAction() {
        val choices =
            Alert.Choices("Interval", listOf(Alert.Option("Short", 1), Alert.Option("Long", 2)), 0)
        val dialog =
            Alert.Dialog(
                "Confirm",
                confirm = Alert.Button("Yes", 1),
                secondary = Alert.Button("Later", 2),
                onDismiss = 0,
            )
        assertEquals(listOf(1, 2), choices.options.map { it.action })
        assertEquals(1, dialog.confirm?.action)
        assertEquals(2, dialog.secondary?.action)
        assertEquals(0, dialog.onDismiss)
    }

    @Test
    fun invalidPickerInputsAreRejected() {
        val day = LocalDate.of(2026, 1, 1)
        assertThrows(IllegalArgumentException::class.java) {
            Alert.Date("Day", day, day.plusDays(1)..day.plusWeeks(1), { it })
        }
        assertThrows(IllegalArgumentException::class.java) {
            Alert.Duration("Length", 1..60, 61, { it })
        }
        assertThrows(IllegalArgumentException::class.java) { Alert.Progress(fraction = Float.NaN) }
    }
}
