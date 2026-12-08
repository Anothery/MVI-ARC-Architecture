package dev.mviarc.testing

import dev.mviarc.Alert
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class RecordingEffectsTest {
    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun recordsHandlerOutputAndRunsSubscriptionsOnTheTestScheduler() = runTest {
        val effects = RecordingEffects<Int, String>(backgroundScope)
        val alert = Alert.Dialog<Int>("Confirm")
        effects.show(alert)
        effects.launchIn(flowOf(1, 2).onEach(effects::dispatch))
        effects.emit("complete")
        effects.clear(alert)
        runCurrent()
        assertEquals(listOf(1, 2), effects.actions)
        assertEquals(listOf(alert), effects.shown)
        assertEquals(listOf(alert), effects.cleared)
        assertEquals(listOf("complete"), effects.events)
    }
}
