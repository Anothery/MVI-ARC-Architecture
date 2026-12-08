package dev.mviarc

import java.time.LocalDate
import java.time.LocalTime

sealed interface Alert<out A> {
    val onDismiss: A?
        get() = null

    class Progress(
        val title: String? = null,
        val message: String? = null,
        val fraction: Float? = null,
    ) : Alert<Nothing> {
        init {
            require(fraction == null || fraction in 0f..1f)
        }
    }

    enum class Failure {
        NETWORK,
        LOGIC,
    }

    class Error<A>(val kind: Failure = Failure.LOGIC, override val onDismiss: A? = null) : Alert<A>

    data class Button<A>(val label: String, val action: A)

    class Dialog<A>(
        val title: String,
        val message: String? = null,
        val confirm: Button<A>? = null,
        val secondary: Button<A>? = null,
        val cancelLabel: String? = null,
        override val onDismiss: A? = null,
    ) : Alert<A>

    data class Option<A>(val label: String, val action: A)

    class Choices<A>(
        val title: String,
        val options: List<Option<A>>,
        override val onDismiss: A? = null,
    ) : Alert<A>

    class Date<A>(
        val title: String,
        val initial: LocalDate,
        val range: ClosedRange<LocalDate>,
        val selected: (LocalDate) -> A,
        override val onDismiss: A? = null,
    ) : Alert<A> {
        init {
            require(initial in range)
        }
    }

    class Time<A>(
        val title: String,
        val initial: LocalTime,
        val selected: (LocalTime) -> A,
        val use24HourClock: Boolean = true,
        override val onDismiss: A? = null,
    ) : Alert<A>

    class TimeRange<A>(
        val title: String,
        val start: LocalTime,
        val end: LocalTime,
        val selected: (LocalTime, LocalTime) -> A,
        val use24HourClock: Boolean = true,
        override val onDismiss: A? = null,
    ) : Alert<A>

    class Duration<A>(
        val title: String,
        val minutes: IntRange,
        val initialMinutes: Int,
        val selected: (Int) -> A,
        override val onDismiss: A? = null,
    ) : Alert<A> {
        init {
            require(minutes.first >= 0 && initialMinutes in minutes)
        }
    }
}
