package dev.mviarc

data class ScreenState<S : MviState, A : MviAction>(val feature: S, val alert: Alert<A>? = null)
