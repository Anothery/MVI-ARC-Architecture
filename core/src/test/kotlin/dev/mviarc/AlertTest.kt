package dev.mviarc

import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.*
import org.junit.Test

class AlertTest {
    private data class Pick(val value: Int) : MviAction

    @Test
    fun pickersReturnTypedActions() {
        val day = LocalDate.of(2026, 1, 1)
        val time = LocalTime.NOON
        val date = Alert.Date("Day", day, day..day.plusWeeks(1), { Pick(it.dayOfMonth) })
        val clock = Alert.Time("Time", time, { Pick(it.hour) })
        val range =
            Alert.TimeRange(
                "Range",
                time,
                time.plusHours(2),
                { start, end -> Pick(end.hour - start.hour) },
            )
        val duration = Alert.Duration("Length", 1..60, 25, ::Pick)
        assertEquals(Pick(2), date.selected(day.plusDays(1)))
        assertEquals(Pick(12), clock.selected(time))
        assertEquals(Pick(2), range.selected(range.start, range.end))
        assertEquals(Pick(60), duration.selected(60))
    }

    @Test
    fun choicesAndButtonsCarryTheirOwnAction() {
        val choices =
            Alert.Choices(
                "Interval",
                listOf(Alert.Option("Short", Pick(1)), Alert.Option("Long", Pick(2))),
                Pick(0),
            )
        val dialog =
            Alert.Dialog(
                "Confirm",
                confirm = Alert.Button("Yes", Pick(1)),
                secondary = Alert.Button("Later", Pick(2)),
                onDismiss = Pick(0),
            )
        assertEquals(listOf(Pick(1), Pick(2)), choices.options.map { it.action })
        assertEquals(Pick(1), dialog.confirm?.action)
        assertEquals(Pick(2), dialog.secondary?.action)
        assertEquals(Pick(0), dialog.onDismiss)
    }

    @Test
    fun invalidPickerInputsAreRejected() {
        val day = LocalDate.of(2026, 1, 1)
        assertThrows(IllegalArgumentException::class.java) {
            Alert.Date("Day", day, day.plusDays(1)..day.plusWeeks(1), { Pick(it.dayOfMonth) })
        }
        assertThrows(IllegalArgumentException::class.java) {
            Alert.Duration("Length", 1..60, 61, ::Pick)
        }
        assertThrows(IllegalArgumentException::class.java) { Alert.Progress(fraction = Float.NaN) }
    }
}
