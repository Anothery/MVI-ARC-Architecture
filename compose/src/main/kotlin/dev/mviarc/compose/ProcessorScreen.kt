package dev.mviarc.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import dev.mviarc.Processor

@Composable
fun <S, A : Any, E> ProcessorScreen(
    processor: Processor<S, A, E>,
    onEvent: (E) -> Unit,
    content: @Composable (S, (A) -> Unit) -> Unit,
) {
    val screen by processor.state.collectAsStateWithLifecycle()
    val owner = LocalLifecycleOwner.current
    val receive by rememberUpdatedState(onEvent)
    LaunchedEffect(owner, processor) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            processor.events.collect { receive(it) }
        }
    }
    content(screen.feature, processor::dispatch)
    AlertHost(screen.alert, processor::respond)
}
