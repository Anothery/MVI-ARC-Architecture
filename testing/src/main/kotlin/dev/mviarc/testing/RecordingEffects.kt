package dev.mviarc.testing

import dev.mviarc.Alert
import dev.mviarc.Effects
import dev.mviarc.MviAction
import dev.mviarc.MviSingleEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.launchIn

class RecordingEffects<A : MviAction, E : MviSingleEvent>(private val scope: CoroutineScope) :
    Effects<A, E> {
    val actions = mutableListOf<A>()
    val events = mutableListOf<E>()
    val shown = mutableListOf<Alert<A>>()
    val cleared = mutableListOf<Alert<A>>()

    override fun dispatch(action: A) {
        actions += action
    }

    override fun show(alert: Alert<A>) {
        shown += alert
    }

    override fun clear(alert: Alert<A>) {
        cleared += alert
    }

    override suspend fun emit(event: E) {
        events += event
    }

    override fun launchIn(flow: Flow<*>): Job = flow.launchIn(scope)
}
