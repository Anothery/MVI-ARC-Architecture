package dev.mviarc

internal data class CounterState(val count: Int = 0) : MviState

internal data class Add(val amount: Int) : MviAction

internal data class Added(val amount: Int) : MviSingleEvent
