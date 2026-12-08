package dev.mviarc.sample

import dev.mviarc.Alert
import dev.mviarc.testing.ProcessorFixture
import dev.mviarc.testing.RecordingEffects
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsTest {
    private class MemoryPreferences(var minutes: Int = 40) : SessionPreferences {
        var unavailable = false

        override suspend fun readMinutes(): Int {
            check(!unavailable)
            return minutes
        }

        override suspend fun saveMinutes(minutes: Int) {
            check(!unavailable)
            this.minutes = minutes
        }
    }

    @Test
    fun resetRequiresConfirmationAndPersistsTheSelectedValue() = runTest {
        val store = MemoryPreferences()
        val screen =
            ProcessorFixture(this, Settings.Loading, SettingsReducer, SettingsActionHandler(store))
        val reset = SettingsAction.Reset("Reset?", "Use default", "Reset", "Cancel")
        screen.dispatch(SettingsAction.Load)
        assertEquals(Settings.Ready(40), screen.state.feature)
        screen.dispatch(reset)
        val first = screen.state.alert as Alert.Dialog
        screen.processor.respond(first)
        runCurrent()
        assertEquals(40, store.minutes)
        assertNull(screen.state.alert)
        assertTrue(screen.events.isEmpty())
        screen.dispatch(reset)
        val second = screen.state.alert as Alert.Dialog
        screen.processor.respond(second, second.confirm!!.action)
        runCurrent()
        assertTrue(screen.state.alert is Alert.Progress)
        advanceTimeBy(400)
        runCurrent()
        assertEquals(Settings.Ready(DEFAULT_MINUTES), screen.state.feature)
        assertEquals(DEFAULT_MINUTES, store.minutes)
        assertEquals(listOf(SettingsEvent.SAVED), screen.events)
        assertNull(screen.state.alert)
    }

    @Test
    fun durationPickerUsesCurrentStateAndAcceptsBothLimits() = runTest {
        val effects = RecordingEffects<SettingsAction, SettingsEvent>(backgroundScope)
        val handler = SettingsActionHandler(MemoryPreferences())
        handler.handle(Settings.Ready(40), SettingsAction.Edit("Length"), effects)
        val picker = effects.shown.single() as Alert.Duration
        assertEquals(40, picker.initialMinutes)
        for (minutes in listOf(sessionMinutes.first, sessionMinutes.last)) {
            handler.handle(Settings.Ready(40), picker.selected(minutes), effects)
            assertEquals(SettingsAction.Loaded(minutes), effects.actions.last())
        }
    }

    @Test
    fun actionsBeforeLoadAndOutOfRangeValuesAreIgnored() = runTest {
        val store = MemoryPreferences()
        val effects = RecordingEffects<SettingsAction, SettingsEvent>(backgroundScope)
        val handler = SettingsActionHandler(store)
        handler.handle(Settings.Loading, SettingsAction.Edit("Length"), effects)
        handler.handle(Settings.Loading, SettingsAction.Save(12), effects)
        for (minutes in listOf(0, 181)) {
            handler.handle(Settings.Ready(40), SettingsAction.Save(minutes), effects)
        }
        assertEquals(40, store.minutes)
        assertTrue(effects.shown.isEmpty())
        assertTrue(effects.events.isEmpty())
        assertTrue(effects.actions.isEmpty())
    }

    @Test
    fun failedLoadCanBeRetried() = runTest {
        val store = MemoryPreferences().apply { unavailable = true }
        val screen =
            ProcessorFixture(this, Settings.Loading, SettingsReducer, SettingsActionHandler(store))
        screen.dispatch(SettingsAction.Load)
        assertEquals(Settings.Unavailable, screen.state.feature)
        store.unavailable = false
        screen.dispatch(SettingsAction.Load)
        assertEquals(Settings.Ready(40), screen.state.feature)
    }

    @Test
    fun failedSaveKeepsThePreviousValueAndEmitsNoSuccessEvent() = runTest {
        val store = MemoryPreferences().apply { unavailable = true }
        val screen =
            ProcessorFixture(
                this,
                Settings.Ready(40),
                SettingsReducer,
                SettingsActionHandler(store),
            )
        screen.dispatch(SettingsAction.Save(15))
        advanceTimeBy(400)
        runCurrent()
        assertEquals(Settings.Ready(40), screen.state.feature)
        assertEquals(Alert.Failure.LOGIC, (screen.state.alert as Alert.Error).kind)
        assertTrue(screen.events.isEmpty())
    }
}
