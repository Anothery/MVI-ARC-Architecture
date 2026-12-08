package dev.mviarc.sample

internal fun interface SessionIdeasInteractor {
    fun ideasFor(minutes: Int): List<String>
}

internal object DemoSessionIdeasInteractor : SessionIdeasInteractor {
    override fun ideasFor(minutes: Int): List<String> =
        listOf("$minutes-minute writing sprint", "Review notes from the last session")
}
