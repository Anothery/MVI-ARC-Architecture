package dev.mviarc

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class StateGuardsTest {
    private sealed interface Phase : MviState {
        data object Loading : Phase

        sealed interface Content : Phase {
            val text: String
        }

        data class Ready(override val text: String) : Content
    }

    private val reducer = Reducer<Phase, MviAction> { state, _ -> state }
    private val handler = ActionHandler<Phase, MviAction, Nothing> { _, _, _ -> }

    @Test
    fun matchingReducerReceivesTheSubtypeAndCanReturnAnotherPhase() {
        val state: Phase = Phase.Ready("draft")
        val next = reducer.reduceOnlyIf(state, Phase.Content::class) { content ->
            assertEquals("draft", content.text)
            Phase.Loading
        }
        assertSame(Phase.Loading, next)
    }

    @Test
    fun mismatchedReducerReturnsTheSameInstanceWithoutCallingTheBlock() {
        val state: Phase = Phase.Ready("draft")
        val next = reducer.reduceOnlyIf(state, Phase.Loading::class) {
            error("Unexpected reduction")
        }
        assertSame(state, next)
    }

    @Test
    fun matchingHandlerAwaitsTheSuspendBlock() = runTest {
        val release = CompletableDeferred<Unit>()
        val seen = mutableListOf<String>()
        val job = launch(start = CoroutineStart.UNDISPATCHED) {
            handler.handleOnlyIf(Phase.Ready("draft"), Phase.Content::class) { content ->
                release.await()
                seen += content.text
            }
            seen += "finished"
        }
        assertTrue(seen.isEmpty())
        release.complete(Unit)
        job.join()
        assertEquals(listOf("draft", "finished"), seen)
    }

    @Test
    fun mismatchedHandlerSkipsTheEffect() = runTest {
        handler.handleOnlyIf(Phase.Loading, Phase.Content::class) {
            error("Unexpected effect")
        }
    }

    @Test
    fun cancellationFromTheHandlerBlockPropagates() = runTest {
        val cancelled = CancellationException("cancelled")
        val result = runCatching {
            handler.handleOnlyIf(Phase.Ready("draft"), Phase.Content::class) { throw cancelled }
        }
        assertSame(cancelled, result.exceptionOrNull())
    }
}
