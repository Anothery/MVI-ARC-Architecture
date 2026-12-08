package dev.mviarc

fun interface Reducer<S : MviState, A : MviAction> {
    fun reduce(state: S, action: A): S
}
