package dev.mviarc

data class ScreenState<S, A>(val feature: S, val alert: Alert<A>? = null)
