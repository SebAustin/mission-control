package dev.missioncontrol.app.panel

import dev.missioncontrol.app.R
import dev.missioncontrol.app.briefing.FailureReason
import org.junit.Assert.assertEquals
import org.junit.Test

class SystemPanelsTest {

    @Test
    fun `rate limited opens an Error Panel that explains the limit and offers no Retry`() {
        val panel = SystemPanels.forFailure(FailureReason.RATE_LIMITED)

        assertEquals(R.string.error_rate_limited_title, panel.title)
        assertEquals(R.string.error_rate_limited_body, panel.body)
        assertEquals(false, panel.canRetry)
    }

    @Test
    fun `every failure opens an Error Panel with its own explanation`() {
        val panels = FailureReason.entries.map(SystemPanels::forFailure)
        assertEquals(FailureReason.entries.size, panels.map { it.body }.distinct().size)
    }

    @Test
    fun `Retry is offered only where trying again can help`() {
        val retryable = FailureReason.entries.filter { SystemPanels.forFailure(it).canRetry }.toSet()
        assertEquals(
            setOf(FailureReason.NETWORK, FailureReason.TIMEOUT, FailureReason.UPSTREAM, FailureReason.NOTHING_VALID),
            retryable,
        )
    }
}
