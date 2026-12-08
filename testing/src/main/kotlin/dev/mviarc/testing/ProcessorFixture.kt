package dev.mviarc.testing

import dev.mviarc.ActionHandler
import dev.mviarc.MviAction
import dev.mviarc.MviSingleEvent
import dev.mviarc.MviState
import dev.mviarc.Processor
import dev.mviarc.Reducer
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent

class ProcessorFixture<S : MviState, A : MviAction, E : MviSingleEvent>(
    private val scope: TestScope,
    initial: S,
    reducer: Reducer<S, A>,
    handler: ActionHandler<S, A, E>,
) {
    val processor = Processor(scope.backgroundScope, initial, reducer, handler)
    val events = mutableListOf<E>()
    val state
        get() = processor.state.value

    init {
        scope.backgroundScope.launch(start = CoroutineStart.UNDISPATCHED) {
            processor.events.collect { events += it }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun dispatch(action: A) {
        processor.dispatch(action)
        scope.runCurrent()
    }
}
