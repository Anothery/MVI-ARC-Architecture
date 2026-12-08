package dev.mviarc

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProcessorTest {
    private val sum = Reducer<Int, Int> { state, action -> state + action }

    @Test
    fun actionsReduceInOrderWhileAHandlerIsSuspended() = runTest {
        val release = CompletableDeferred<Unit>()
        val seen = mutableListOf<Pair<Int, Int>>()
        val processor =
            Processor<Int, Int, Unit>(
                backgroundScope,
                0,
                sum,
                { state, action, effects ->
                    seen += state to action
                    if (action == 1) {
                        release.await()
                        effects.dispatch(4)
                    }
                },
            )
        processor.start(1)
        processor.start(1)
        processor.dispatch(2)
        runCurrent()
        assertEquals(3, processor.state.value.feature)
        assertEquals(listOf(1 to 1), seen)
        release.complete(Unit)
        runCurrent()
        assertEquals(listOf(1 to 1, 3 to 2, 7 to 4), seen)
    }

    @Test
    fun replacingAnAlertInvalidatesOldResponses() = runTest {
        val first = Alert.Dialog<Int>("first", onDismiss = 10)
        val second = Alert.Dialog<Int>("second", onDismiss = 20)
        val processor =
            Processor<Int, Int, Unit>(
                backgroundScope,
                0,
                sum,
                { _, action, effects ->
                    when (action) {
                        1 -> effects.show(first)
                        2 -> effects.show(second)
                    }
                },
            )
        processor.dispatch(1)
        runCurrent()
        assertSame(first, processor.state.value.alert)
        processor.dispatch(2)
        runCurrent()
        processor.respond(first)
        runCurrent()
        assertSame(second, processor.state.value.alert)
        assertEquals(3, processor.state.value.feature)
        processor.respond(second)
        processor.respond(second)
        runCurrent()
        assertEquals(ScreenState<Int, Int>(23), processor.state.value)
    }

    @Test
    fun eventsReachOnlyActiveCollectors() = runTest {
        val processor =
            Processor<Int, Int, Int>(
                backgroundScope,
                0,
                sum,
                { _, action, effects -> effects.emit(action) },
            )
        processor.dispatch(1)
        runCurrent()
        val received = mutableListOf<Int>()
        backgroundScope.launch(start = CoroutineStart.UNDISPATCHED) {
            processor.events.collect { received += it }
        }
        processor.dispatch(2)
        runCurrent()
        assertEquals(listOf(2), received)
    }

    @Test
    fun clearingProgressCannotHideANewerDialog() = runTest {
        val dialog = Alert.Dialog<Int>("Continue?")
        val processor =
            Processor<Int, Int, Unit>(
                backgroundScope,
                0,
                sum,
                { _, _, effects -> effects.withProgress { effects.show(dialog) } },
            )
        processor.dispatch(1)
        runCurrent()
        advanceTimeBy(400)
        runCurrent()
        assertSame(dialog, processor.state.value.alert)
    }

    @Test
    fun nestedProgressStaysVisibleUntilTheLastOperationFinishes() = runTest {
        val outer = Alert.Progress()
        val inner = Alert.Progress()
        val processor =
            Processor<Int, Int, Unit>(
                backgroundScope,
                0,
                sum,
                { _, action, effects ->
                    when (action) {
                        1 -> effects.show(outer)
                        2 -> effects.show(inner)
                        3 -> effects.clear(inner)
                        4 -> effects.clear(outer)
                    }
                },
            )
        processor.dispatch(1)
        processor.dispatch(2)
        runCurrent()
        assertSame(inner, processor.state.value.alert)
        processor.dispatch(3)
        runCurrent()
        assertSame(outer, processor.state.value.alert)
        processor.dispatch(4)
        runCurrent()
        assertNull(processor.state.value.alert)
    }

    @Test
    fun failureInHandlerOrSubscriptionCanBecomeAnAlert() = runTest {
        val processor =
            Processor<Int, Int, Unit>(
                backgroundScope,
                0,
                sum,
                { _, action, effects ->
                    if (action == 1) error("handler")
                    effects.launchIn(flow<Unit> { error("subscription") })
                },
                onFailure = { Alert.Dialog(it.message.orEmpty()) },
            )
        processor.dispatch(1)
        runCurrent()
        assertEquals("handler", (processor.state.value.alert as Alert.Dialog).title)
        processor.dispatch(2)
        runCurrent()
        assertEquals("subscription", (processor.state.value.alert as Alert.Dialog).title)
    }

    @Test
    fun failedReductionPreservesStateAndSkipsTheHandler() = runTest {
        val seen = mutableListOf<Int>()
        val processor =
            Processor<Int, Int, Unit>(
                backgroundScope,
                5,
                { _, _ -> error("invalid action") },
                { _, action, _ -> seen += action },
            )
        processor.dispatch(1)
        runCurrent()
        assertEquals(5, processor.state.value.feature)
        assertTrue(processor.state.value.alert is Alert.Error)
        assertTrue(seen.isEmpty())
    }

    @Test
    fun closeCancelsSubscriptionsAndDropsLaterActions() = runTest {
        val stopped = CompletableDeferred<Unit>()
        val processor =
            Processor<Int, Int, Unit>(
                backgroundScope,
                0,
                sum,
                { _, _, effects ->
                    effects.launchIn(
                        flow<Unit> {
                            try {
                                awaitCancellation()
                            } finally {
                                stopped.complete(Unit)
                            }
                        }
                    )
                },
            )
        processor.dispatch(1)
        runCurrent()
        processor.close()
        processor.dispatch(2)
        runCurrent()
        assertTrue(stopped.isCompleted)
        assertEquals(1, processor.state.value.feature)
    }
}
