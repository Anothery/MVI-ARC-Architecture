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
    private val sum =
        Reducer<CounterState, Add> { state, action -> CounterState(state.count + action.amount) }

    @Test
    fun actionsReduceInOrderWhileAHandlerIsSuspended() = runTest {
        val release = CompletableDeferred<Unit>()
        val seen = mutableListOf<Pair<Int, Int>>()
        val processor =
            Processor<CounterState, Add, Nothing>(
                backgroundScope,
                CounterState(),
                sum,
                { state, action, effects ->
                    seen += state.count to action.amount
                    if (action.amount == 1) {
                        release.await()
                        effects.dispatch(Add(4))
                    }
                },
            )
        processor.start(Add(1))
        processor.start(Add(1))
        processor.dispatch(Add(2))
        runCurrent()
        assertEquals(CounterState(3), processor.state.value.feature)
        assertEquals(listOf(1 to 1), seen)
        release.complete(Unit)
        runCurrent()
        assertEquals(listOf(1 to 1, 3 to 2, 7 to 4), seen)
    }

    @Test
    fun replacingAnAlertInvalidatesOldResponses() = runTest {
        val first = Alert.Dialog<Add>("first", onDismiss = Add(10))
        val second = Alert.Dialog<Add>("second", onDismiss = Add(20))
        val processor =
            Processor<CounterState, Add, Nothing>(
                backgroundScope,
                CounterState(),
                sum,
                { _, action, effects ->
                    when (action.amount) {
                        1 -> effects.show(first)
                        2 -> effects.show(second)
                    }
                },
            )
        processor.dispatch(Add(1))
        runCurrent()
        assertSame(first, processor.state.value.alert)
        processor.dispatch(Add(2))
        runCurrent()
        processor.respond(first)
        runCurrent()
        assertSame(second, processor.state.value.alert)
        assertEquals(CounterState(3), processor.state.value.feature)
        processor.respond(second)
        processor.respond(second)
        runCurrent()
        assertEquals(ScreenState<CounterState, Add>(CounterState(23)), processor.state.value)
    }

    @Test
    fun eventsReachOnlyActiveCollectors() = runTest {
        val processor =
            Processor<CounterState, Add, Added>(
                backgroundScope,
                CounterState(),
                sum,
                { _, action, effects -> effects.emit(Added(action.amount)) },
            )
        processor.dispatch(Add(1))
        runCurrent()
        val received = mutableListOf<Added>()
        backgroundScope.launch(start = CoroutineStart.UNDISPATCHED) {
            processor.events.collect { received += it }
        }
        processor.dispatch(Add(2))
        runCurrent()
        assertEquals(listOf(Added(2)), received)
    }

    @Test
    fun clearingProgressCannotHideANewerDialog() = runTest {
        val dialog = Alert.Dialog<Add>("Continue?")
        val processor =
            Processor<CounterState, Add, Nothing>(
                backgroundScope,
                CounterState(),
                sum,
                { _, _, effects -> effects.withProgress { effects.show(dialog) } },
            )
        processor.dispatch(Add(1))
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
            Processor<CounterState, Add, Nothing>(
                backgroundScope,
                CounterState(),
                sum,
                { _, action, effects ->
                    when (action.amount) {
                        1 -> effects.show(outer)
                        2 -> effects.show(inner)
                        3 -> effects.clear(inner)
                        4 -> effects.clear(outer)
                    }
                },
            )
        processor.dispatch(Add(1))
        processor.dispatch(Add(2))
        runCurrent()
        assertSame(inner, processor.state.value.alert)
        processor.dispatch(Add(3))
        runCurrent()
        assertSame(outer, processor.state.value.alert)
        processor.dispatch(Add(4))
        runCurrent()
        assertNull(processor.state.value.alert)
    }

    @Test
    fun failureInHandlerOrSubscriptionCanBecomeAnAlert() = runTest {
        val processor =
            Processor<CounterState, Add, Nothing>(
                backgroundScope,
                CounterState(),
                sum,
                { _, action, effects ->
                    if (action.amount == 1) error("handler")
                    effects.launchIn(flow<Unit> { error("subscription") })
                },
                onFailure = { Alert.Dialog(it.message.orEmpty()) },
            )
        processor.dispatch(Add(1))
        runCurrent()
        assertEquals("handler", (processor.state.value.alert as Alert.Dialog).title)
        processor.dispatch(Add(2))
        runCurrent()
        assertEquals("subscription", (processor.state.value.alert as Alert.Dialog).title)
    }

    @Test
    fun failedReductionPreservesStateAndSkipsTheHandler() = runTest {
        val seen = mutableListOf<Int>()
        val processor =
            Processor<CounterState, Add, Nothing>(
                backgroundScope,
                CounterState(5),
                { _, _ -> error("invalid action") },
                { _, action, _ -> seen += action.amount },
            )
        processor.dispatch(Add(1))
        runCurrent()
        assertEquals(CounterState(5), processor.state.value.feature)
        assertTrue(processor.state.value.alert is Alert.Error)
        assertTrue(seen.isEmpty())
    }

    @Test
    fun closeCancelsSubscriptionsAndDropsLaterActions() = runTest {
        val stopped = CompletableDeferred<Unit>()
        val processor =
            Processor<CounterState, Add, Nothing>(
                backgroundScope,
                CounterState(),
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
        processor.dispatch(Add(1))
        runCurrent()
        processor.close()
        processor.dispatch(Add(2))
        runCurrent()
        assertTrue(stopped.isCompleted)
        assertEquals(CounterState(1), processor.state.value.feature)
    }
}
