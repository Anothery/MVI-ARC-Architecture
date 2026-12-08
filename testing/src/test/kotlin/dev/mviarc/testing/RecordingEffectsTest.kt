package dev.mviarc.testing

import dev.mviarc.Alert
import dev.mviarc.MviAction
import dev.mviarc.MviSingleEvent
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class RecordingEffectsTest {
    private data class Item(val id: Int) : MviAction

    private data object Complete : MviSingleEvent

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun recordsHandlerOutputAndRunsSubscriptionsOnTheTestScheduler() = runTest {
        val effects = RecordingEffects<Item, Complete>(backgroundScope)
        val alert = Alert.Dialog<Item>("Confirm")
        effects.show(alert)
        effects.launchIn(flowOf(Item(1), Item(2)).onEach(effects::dispatch))
        effects.emit(Complete)
        effects.clear(alert)
        runCurrent()
        assertEquals(listOf(Item(1), Item(2)), effects.actions)
        assertEquals(listOf(alert), effects.shown)
        assertEquals(listOf(alert), effects.cleared)
        assertEquals(listOf(Complete), effects.events)
    }
}
