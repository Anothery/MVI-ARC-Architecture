package dev.mviarc

import org.junit.Assert.assertEquals
import org.junit.Test

class ContractBoundsTest {
    @Test
    fun processorAndHandlerRequireTheSameThreeMarkerTypes() {
        val markers =
            listOf(MviState::class.java, MviAction::class.java, MviSingleEvent::class.java)
        for (api in listOf(Processor::class.java, ActionHandler::class.java)) {
            assertEquals(markers, api.typeParameters.map { it.bounds.single() })
        }
    }
}
