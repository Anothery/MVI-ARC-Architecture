package dev.mviarc

import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class Processor<S : MviState, A : MviAction, E : MviSingleEvent>(
    scope: CoroutineScope,
    initial: S,
    private val reducer: Reducer<S, A>,
    handler: ActionHandler<S, A, E>,
    private val onFailure: (Exception) -> Alert<A> = { Alert.Error() },
) {
    private val lifetime = Job(requireNotNull(scope.coroutineContext[Job]))
    private val workers = CoroutineScope(scope.coroutineContext + lifetime)
    private val updates = Channel<() -> Unit>(Channel.UNLIMITED)
    private val handled = Channel<Pair<S, A>>(Channel.UNLIMITED)
    private val initialized = AtomicBoolean()
    private val screen = MutableStateFlow(ScreenState<S, A>(initial))
    private val outgoing = MutableSharedFlow<E>()
    private val progress = mutableListOf<Alert.Progress>()

    val state = screen.asStateFlow()
    val events = outgoing.asSharedFlow()

    private val effects =
        object : Effects<A, E> {
            override fun dispatch(action: A) = this@Processor.dispatch(action)

            override fun show(alert: Alert<A>) {
                updates.trySend { showAlert(alert) }
            }

            override fun clear(alert: Alert<A>) {
                updates.trySend { clearAlert(alert) }
            }

            override suspend fun emit(event: E) = outgoing.emit(event)

            override fun launchIn(flow: Flow<*>): Job =
                workers.launch {
                    try {
                        flow.collect {}
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        show(onFailure(failure))
                    }
                }
        }

    init {
        lifetime.invokeOnCompletion {
            updates.cancel()
            handled.cancel()
        }
        workers.launch { for (update in updates) update() }
        workers.launch {
            for ((snapshot, action) in handled) {
                try {
                    handler.handle(snapshot, action, effects)
                } catch (cancelled: CancellationException) {
                    currentCoroutineContext().ensureActive()
                } catch (failure: Exception) {
                    effects.show(onFailure(failure))
                }
            }
        }
    }

    fun start(action: A) {
        if (initialized.compareAndSet(false, true)) dispatch(action)
    }

    fun dispatch(action: A) {
        updates.trySend { applyAction(action) }
    }

    fun respond(alert: Alert<A>, action: A? = alert.onDismiss) {
        updates.trySend {
            if (screen.value.alert === alert) {
                clearAlert(alert)
                action?.let(::applyAction)
            }
        }
    }

    fun close() = lifetime.cancel()

    private fun applyAction(action: A) {
        val next =
            try {
                reducer.reduce(screen.value.feature, action)
            } catch (failure: Exception) {
                showAlert(onFailure(failure))
                return
            }
        screen.value = screen.value.copy(feature = next)
        handled.trySend(next to action)
    }

    private fun showAlert(alert: Alert<A>) {
        if (alert is Alert.Progress) {
            progress.remove(alert)
            progress.add(alert)
        } else {
            progress.clear()
        }
        screen.value = screen.value.copy(alert = alert)
    }

    private fun clearAlert(alert: Alert<A>) {
        if (alert is Alert.Progress) progress.remove(alert)
        if (screen.value.alert === alert) {
            screen.value = screen.value.copy(alert = progress.lastOrNull())
        }
    }
}
