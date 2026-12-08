package dev.mviarc

fun interface ActionHandler<S : MviState, A : MviAction, E : MviSingleEvent> {
    suspend fun handle(state: S, action: A, effects: Effects<A, E>)
}
