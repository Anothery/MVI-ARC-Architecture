package dev.mviarc

import java.util.logging.Logger
import kotlin.reflect.KClass

private val logger = Logger.getLogger("dev.mviarc")

fun <S : MviState, State : S> Reducer<S, *>.reduceOnlyIf(
    state: S,
    clazz: KClass<State>,
    reduce: (State) -> S,
): S {
    val type = clazz.java
    if (type.isInstance(state)) return reduce(type.cast(state))

    logger.warning("reduceOnlyIf expected ${type.simpleName}, got ${state.javaClass.simpleName}")
    return state
}

suspend fun <S : MviState, State : S> ActionHandler<S, *, *>.handleOnlyIf(
    state: S,
    clazz: KClass<State>,
    handle: suspend (State) -> Unit,
) {
    val type = clazz.java
    if (type.isInstance(state)) {
        handle(type.cast(state))
    } else {
        logger.finer("handleOnlyIf expected ${type.simpleName}, got ${state.javaClass.simpleName}")
    }
}
