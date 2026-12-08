package dev.mviarc

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

suspend fun <A : MviAction, E : MviSingleEvent, T : Any> Effects<A, E>.withProgress(
    timeoutMillis: Long = 10_000,
    minimumMillis: Long = 400,
    onErrorDismiss: A? = null,
    block: suspend () -> T,
): T? = coroutineScope {
    require(timeoutMillis > 0 && minimumMillis >= 0)
    val progress = Alert.Progress()
    show(progress)
    val minimum = launch { delay(minimumMillis) }
    var failure: Alert.Failure? = null
    try {
        val result =
            try {
                withTimeoutOrNull(timeoutMillis) { block() }
                    .also { if (it == null) failure = Alert.Failure.NETWORK }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                failure = Alert.Failure.LOGIC
                null
            }
        minimum.join()
        result
    } finally {
        clear(progress)
        currentCoroutineContext().ensureActive()
        failure?.let { show(Alert.Error(it, onErrorDismiss)) }
    }
}
