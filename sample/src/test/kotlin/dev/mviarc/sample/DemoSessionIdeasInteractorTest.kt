package dev.mviarc.sample

import org.junit.Assert.assertEquals
import org.junit.Test

class DemoSessionIdeasInteractorTest {
    @Test
    fun writingSprintUsesTheRequestedSessionLength() {
        for (minutes in listOf(1, 45)) {
            assertEquals(
                listOf("$minutes-minute writing sprint", "Review notes from the last session"),
                DemoSessionIdeasInteractor.ideasFor(minutes),
            )
        }
    }
}
