package dev.mviarc

fun interface Reducer<S, A> {
    fun reduce(state: S, action: A): S
}
