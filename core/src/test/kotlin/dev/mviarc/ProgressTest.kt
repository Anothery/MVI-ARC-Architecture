package dev.mviarc

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProgressTest {
    private fun TestScope.processor(block: suspend () -> Unit) =
        Processor<Int, Int, Unit>(
                backgroundScope,
                0,
                { state, action -> state + action },
                { _, action, effects ->
                    if (action == 1) {
                        effects.withProgress(1_000, 400, onErrorDismiss = 2, block)
                    }
                },
            )
            .also { it.dispatch(1) }

    @Test
    fun successfulProgressHonorsMinimumVisibility() = runTest {
        val processor = processor {}
        runCurrent()
        assertTrue(processor.state.value.alert is Alert.Progress)
        advanceTimeBy(399)
        runCurrent()
        assertTrue(processor.state.value.alert is Alert.Progress)
        advanceTimeBy(1)
        runCurrent()
        assertNull(processor.state.value.alert)
    }

    @Test
    fun timeoutBecomesNetworkErrorWithDismissAction() = runTest {
        val processor = processor { awaitCancellation() }
        runCurrent()
        advanceTimeBy(1_000)
        runCurrent()
        val alert = processor.state.value.alert as Alert.Error
        assertEquals(Alert.Failure.NETWORK, alert.kind)
        processor.respond(alert)
        runCurrent()
        assertEquals(3, processor.state.value.feature)
    }

    @Test
    fun exceptionBecomesLogicError() = runTest {
        val processor = processor { error("disk") }
        advanceTimeBy(400)
        runCurrent()
        assertEquals(Alert.Failure.LOGIC, (processor.state.value.alert as Alert.Error).kind)
    }

    @Test
    fun cancellationOfOperationClearsProgressWithoutError() = runTest {
        val processor = processor { throw kotlinx.coroutines.CancellationException() }
        runCurrent()
        assertNull(processor.state.value.alert)
        processor.dispatch(3)
        runCurrent()
        assertEquals(4, processor.state.value.feature)
    }
}
