package dev.mviarc

fun interface ActionHandler<S, A, E> {
    suspend fun handle(state: S, action: A, effects: Effects<A, E>)
}
