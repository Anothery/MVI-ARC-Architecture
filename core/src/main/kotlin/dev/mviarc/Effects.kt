package dev.mviarc

import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow

interface Effects<A : MviAction, E : MviSingleEvent> {
    fun dispatch(action: A)

    fun show(alert: Alert<A>)

    fun clear(alert: Alert<A>)

    suspend fun emit(event: E)

    fun launchIn(flow: Flow<*>): Job
}
